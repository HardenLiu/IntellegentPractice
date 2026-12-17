package com.medops.lab;

import com.medops.common.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Linux 终端 WebSocket 集成测试（端到端）。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class TerminalWebSocketTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Test
    void terminalConnectsAndExecutesCommand() throws Exception {
        String token = tokenProvider.generateToken(1L, "admin", "ADMIN");

        BlockingQueue<String> messages = new LinkedBlockingQueue<>();
        StandardWebSocketClient client = new StandardWebSocketClient();
        WebSocketSession session = client.execute(
                new TextWebSocketHandler() {
                    @Override
                    protected void handleTextMessage(WebSocketSession s, TextMessage message) {
                        messages.add(message.getPayload());
                    }
                },
                "ws://localhost:" + port + "/ws/terminal?token=" + token
        ).get(5, TimeUnit.SECONDS);
        assertNotNull(session);

        // 连接后应收到欢迎语 + 提示符
        String first = messages.poll(5, TimeUnit.SECONDS);
        assertNotNull(first, "应在连接后收到欢迎消息");
        assertTrue(first.contains("output"));
        String prompt = messages.poll(5, TimeUnit.SECONDS);
        assertNotNull(prompt, "应在欢迎消息后收到提示符");
        assertTrue(prompt.contains("prompt"));

        // 发送 pwd 命令，应收到包含 /home/medops 的输出
        session.sendMessage(new TextMessage("{\"type\":\"input\",\"text\":\"pwd\"}"));
        String output = awaitMessageContaining(messages, "/home/medops");
        assertNotNull(output, "应收到 pwd 命令的输出");
        assertTrue(output.contains("output"));

        session.close();
    }

    @Test
    void terminalRejectsMissingToken() throws Exception {
        StandardWebSocketClient client = new StandardWebSocketClient();
        BlockingQueue<String> messages = new LinkedBlockingQueue<>();
        client.execute(
                new TextWebSocketHandler() {
                    @Override
                    protected void handleTextMessage(WebSocketSession s, TextMessage message) {
                        messages.add(message.getPayload());
                    }
                },
                "ws://localhost:" + port + "/ws/terminal"
        ).get(5, TimeUnit.SECONDS);
        // 无 token 时连接应被关闭，不发送任何消息
        String msg = messages.poll(2, TimeUnit.SECONDS);
        assertTrue(msg == null || msg.isBlank(), "无 token 连接不应收到终端消息");
    }

    private String awaitMessageContaining(BlockingQueue<String> queue, String needle) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < deadline) {
            String msg = queue.poll(200, TimeUnit.MILLISECONDS);
            if (msg != null && msg.contains(needle)) {
                return msg;
            }
        }
        return null;
    }
}
