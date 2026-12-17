package com.medops;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medops.module.auth.dto.LoginRequest;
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
 * 学习路线 / 知识库 / 首页聚合 集成测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LearningIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String token;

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
    }

    @Test
    void listLearningPathsReturnsSeededPaths() throws Exception {
        mockMvc.perform(get("/api/learning-paths"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(7))
                .andExpect(jsonPath("$.data[0].code").value("linux"));
    }

    @Test
    void pathDetailContainsModulesAndProgress() throws Exception {
        mockMvc.perform(get("/api/learning-paths/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.path.code").value("linux"))
                .andExpect(jsonPath("$.data.totalModules").value(3))
                .andExpect(jsonPath("$.data.modules.length()").value(3));
    }

    @Test
    void completeModuleThenProgressReflectsIt() throws Exception {
        // 初始进度为 0
        mockMvc.perform(get("/api/learning-progress").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].completedModules").value(0));

        // 完成 Linux 路线第 1 个模块
        mockMvc.perform(post("/api/learning-progress/modules/1/complete")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(get("/api/learning-progress").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].completedModules").value(1))
                .andExpect(jsonPath("$.data[0].progressPercent").value(33));
    }

    @Test
    void knowledgePointsCanBeListedAndRead() throws Exception {
        mockMvc.perform(get("/api/knowledge/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(7));

        mockMvc.perform(get("/api/knowledge/modules/1/points"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(5));

        mockMvc.perform(get("/api/knowledge/points/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.title").value("pwd 命令"));
    }

    @Test
    void dashboardAggregatesRealData() throws Exception {
        mockMvc.perform(get("/api/dashboard").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.totalModules").value(21))
                .andExpect(jsonPath("$.data.completedModules").value(0))
                .andExpect(jsonPath("$.data.paths.length()").value(7))
                .andExpect(jsonPath("$.data.abilities.length()").value(9))
                .andExpect(jsonPath("$.data.hospitalSystems.length()").value(6))
                .andExpect(jsonPath("$.data.suggestions").isArray());
    }

    @Test
    void progressRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/learning-progress"))
                .andExpect(status().isUnauthorized());
    }
}
