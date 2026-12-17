package com.medops.lab;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medops.common.exception.BusinessException;
import com.medops.module.auth.dto.LoginRequest;
import com.medops.module.lab.LabService;
import com.medops.module.lab.dto.EnvironmentResponse;
import com.medops.module.lab.dto.ScoreDetail;
import com.medops.module.lab.dto.ServerStateResponse;
import com.medops.module.lab.dto.SessionResponse;
import com.medops.module.lab.dto.SnapshotResponse;
import com.medops.module.lab.dto.StartSessionRequest;
import com.medops.module.lab.dto.TaskResponse;
import com.medops.module.lab.sim.LinuxCommandEngine;
import com.medops.module.lab.sim.SimulatedSystem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 实验室集成测试：三环境、15 任务、状态驱动评分、快照/恢复/重置、用户隔离、多服务器隔离。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LabIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private LabService labService;

    private final LinuxCommandEngine engine = new LinuxCommandEngine();

    private String token;
    private Long userId;

    @BeforeEach
    void login() throws Exception {
        LoginRequest login = new LoginRequest();
        login.setUsername("admin");
        login.setPassword("admin123");
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isOk())
                .andReturn();
        token = objectMapper.readTree(result.getResponse().getContentAsString()).get("data").get("token").asText();
        MvcResult me = mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn();
        userId = objectMapper.readTree(me.getResponse().getContentAsString()).get("data").get("id").asLong();
    }

    @Test
    void listAllEnvironments() throws Exception {
        mockMvc.perform(get("/api/labs/environments").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(8))
                .andExpect(jsonPath("$.data[0].code").value("his-server"))
                .andExpect(jsonPath("$.data[1].code").value("lis-server"))
                .andExpect(jsonPath("$.data[2].code").value("pacs-server"))
                .andExpect(jsonPath("$.data[3].code").value("mysql-server"))
                .andExpect(jsonPath("$.data[4].code").value("java-server"))
                .andExpect(jsonPath("$.data[5].code").value("docker-host"))
                .andExpect(jsonPath("$.data[6].code").value("hospital"))
                .andExpect(jsonPath("$.data[7].code").value("network-lab"));
    }

    @Test
    void listThirtySixTasksTotal() {
        List<EnvironmentResponse> envs = labService.listEnvironments();
        int total = envs.stream().mapToInt(e -> labService.listTasks(e.id()).size()).sum();
        assertEquals(36, total);
    }

    @Test
    void sessionStartsWithInjectedFault() {
        Long envId = envId("his-server");
        Long taskId = taskId(envId, "MySQL 服务故障排查");
        SessionResponse s = labService.startSession(userId, new StartSessionRequest(envId, taskId));
        SimulatedSystem state = labService.getSessionState(userId, s.id());
        assertFalse(state.isServiceActive("mysql"), "任务应注入 MySQL 停止故障");
        assertTrue(state.isServiceActive("nginx"), "其他服务应保持正常");
    }

    @Test
    void stateDrivenScoringRequiresActualRepair() {
        Long envId = envId("his-server");
        Long taskId = taskId(envId, "MySQL 服务故障排查");

        // 场景 G：只输入命令但未修复状态 → 不能满分且未完成
        SessionResponse s1 = labService.startSession(userId, new StartSessionRequest(envId, taskId));
        labService.recordOperation(s1.id(), userId, "systemctl status mysql", "", 0);
        labService.recordOperation(s1.id(), userId, "systemctl start mysql", "", 0);
        ScoreDetail d1 = labService.finishSession(userId, s1.id());
        assertFalse(d1.completed(), "未达成目标状态不应判定完成");
        assertTrue(d1.score() < 150, "仅输入命令不能得满分");

        // 完整修复并验证 → 完成且高分
        SessionResponse s2 = labService.startSession(userId, new StartSessionRequest(envId, taskId));
        labService.recordOperation(s2.id(), userId, "systemctl status mysql", "", 0);
        SimulatedSystem state = labService.getSessionState(userId, s2.id());
        state.startService("mysql"); // 模拟终端执行 systemctl start mysql
        labService.recordOperation(s2.id(), userId, "systemctl start mysql", "", 0);
        labService.recordOperation(s2.id(), userId, "systemctl status mysql", "", 0);
        ScoreDetail d2 = labService.finishSession(userId, s2.id());
        assertTrue(d2.completed(), "修复后应判定完成");
        assertTrue(d2.stateScore() == d2.stateTotal(), "最终状态应全部达标");
        assertTrue(d2.score() > d1.score(), "完成修复的得分应高于只输入命令的得分");
    }

    @Test
    void snapshotRestoreAndReset() {
        Long envId = envId("his-server");
        Long taskId = taskId(envId, "MySQL 服务故障排查");
        SessionResponse s = labService.startSession(userId, new StartSessionRequest(envId, taskId));
        SimulatedSystem state = labService.getSessionState(userId, s.id());

        // 修复 MySQL
        state.startService("mysql");
        assertTrue(state.isServiceActive("mysql"));

        // 快照
        SnapshotResponse snap = labService.createSnapshot(userId, s.id(), "已修复");
        assertNotNull(snap);

        // 再次破坏
        state.stopService("mysql");
        assertFalse(state.isServiceActive("mysql"));

        // 恢复快照
        labService.restoreSnapshot(userId, s.id(), snap.id());
        assertTrue(labService.getSessionState(userId, s.id()).isServiceActive("mysql"));

        // 重置：应重新注入故障
        labService.resetSession(userId, s.id());
        assertFalse(labService.getSessionState(userId, s.id()).isServiceActive("mysql"));
    }

    @Test
    void multiServerIsolation() {
        Long hisId = envId("his-server");
        Long lisId = envId("lis-server");
        SessionResponse his = labService.startSession(userId, new StartSessionRequest(hisId, null));
        SessionResponse lis = labService.startSession(userId, new StartSessionRequest(lisId, null));

        SimulatedSystem hisState = labService.getSessionState(userId, his.id());
        SimulatedSystem lisState = labService.getSessionState(userId, lis.id());

        // 在 HIS 上创建文件
        engine.execute("touch /home/medops/only-his.txt", hisState);
        assertNotNull(hisState.resolve("/home/medops/only-his.txt"));
        // LIS 上不存在（独立文件系统）
        assertTrue(lisState.resolve("/home/medops/only-his.txt") == null);
    }

    @Test
    void serverStateEndpoint() throws Exception {
        Long envId = envId("his-server");
        SessionResponse s = labService.startSession(userId, new StartSessionRequest(envId, null));
        mockMvc.perform(get("/api/labs/sessions/" + s.id() + "/state").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.hostname").value("his-server"))
                .andExpect(jsonPath("$.data.services.length()").value(6));
    }

    @Test
    void userIsolationForbidsForeignSession() {
        Long envId = envId("his-server");
        SessionResponse s = labService.startSession(userId, new StartSessionRequest(envId, null));
        assertThrows(BusinessException.class, () -> labService.getSessionState(99999L, s.id()));
    }

    @Test
    void taskResponseDoesNotExposeAnswer() {
        Long envId = envId("his-server");
        List<TaskResponse> tasks = labService.listTasks(envId);
        assertFalse(tasks.isEmpty());
        // 参考答案/评分规则不应出现在任务视图
        String json = "";
        try {
            json = objectMapper.writeValueAsString(tasks.get(0));
        } catch (Exception ignored) {
        }
        assertFalse(json.contains("targetState"));
        assertFalse(json.contains("expectedCommands"));
        assertFalse(json.contains("solution"));
    }

    // ---- 辅助 ----

    private Long envId(String code) {
        return labService.listEnvironments().stream()
                .filter(e -> code.equals(e.code())).findFirst().orElseThrow().id();
    }

    private Long taskId(Long envId, String title) {
        return labService.listTasks(envId).stream()
                .filter(t -> title.equals(t.title())).findFirst().orElseThrow().id();
    }
}
