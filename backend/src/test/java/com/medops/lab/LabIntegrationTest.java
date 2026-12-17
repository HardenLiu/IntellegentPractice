package com.medops.lab;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medops.module.auth.dto.LoginRequest;
import com.medops.module.lab.LabService;
import com.medops.module.lab.dto.StartSessionRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 实验室（环境 / 任务 / 会话 / 评分）集成测试。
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
        token = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("data").get("token").asText();

        MvcResult me = mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        userId = objectMapper.readTree(me.getResponse().getContentAsString())
                .get("data").get("id").asLong();
    }

    @Test
    void listEnvironmentsReturnsSeededLinuxEnv() throws Exception {
        mockMvc.perform(get("/api/labs/environments").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].code").value("linux-server"))
                .andExpect(jsonPath("$.data[0].taskCount").value(4));
    }

    @Test
    void listTasksReturnsFourSeededTasks() throws Exception {
        mockMvc.perform(get("/api/labs/environments/1/tasks").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(4))
                .andExpect(jsonPath("$.data[0].title").value("熟悉基础命令"));
    }

    @Test
    void sessionLifecycleAndScoring() throws Exception {
        StartSessionRequest req = new StartSessionRequest(1L, 1L);
        MvcResult start = mockMvc.perform(post("/api/labs/sessions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("RUNNING"))
                .andReturn();
        long sessionId = objectMapper.readTree(start.getResponse().getContentAsString())
                .get("data").get("id").asLong();

        // 活跃会话应指向刚启动的会话
        mockMvc.perform(get("/api/labs/sessions/active").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(sessionId));

        // 模拟终端执行了两个目标命令
        labService.recordOperation(sessionId, userId, "pwd", "/home/medops", 0);
        labService.recordOperation(sessionId, userId, "ls", "readme.txt  scripts", 0);

        // 完成会话应得到满分
        mockMvc.perform(post("/api/labs/sessions/" + sessionId + "/finish")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.score").value(100));

        mockMvc.perform(get("/api/labs/sessions/" + sessionId + "/operations")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].isCorrect").value(1))
                .andExpect(jsonPath("$.data[1].isCorrect").value(1));
    }

    @Test
    void labEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/labs/environments"))
                .andExpect(status().isUnauthorized());
    }
}
