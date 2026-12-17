package com.medops.module.lab.terminal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medops.common.security.JwtTokenProvider;
import com.medops.module.lab.LabService;
import com.medops.module.lab.sim.CommandResult;
import com.medops.module.lab.sim.LinuxCommandEngine;
import com.medops.module.lab.sim.SimulatedSystem;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Linux 交互式终端 WebSocket 处理器。
 * 每个连接持有独立的模拟系统状态，命令仅由 {@link LinuxCommandEngine} 解释，
 * 不执行宿主机 Shell。通过 query 参数 token 认证，可选携带 sessionId 以记录操作。
 */
@Slf4j
@Component
public class TerminalWebSocketHandler extends TextWebSocketHandler {

    private static final String WELCOME = "欢迎使用 MedOps Lab 模拟 Linux 终端。\r\n"
            + "（仅运行受限模拟命令，不执行宿主机 Shell）\r\n"
            + "输入 help 查看可用命令，输入 clear 清屏。\r\n";

    private final JwtTokenProvider tokenProvider;
    private final LabService labService;
    private final LinuxCommandEngine engine = new LinuxCommandEngine();
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final Map<String, TerminalState> states = new ConcurrentHashMap<>();

    public TerminalWebSocketHandler(JwtTokenProvider tokenProvider, LabService labService) {
        this.tokenProvider = tokenProvider;
        this.labService = labService;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Long userId = resolveUserId(session);
        if (userId == null) {
            log.warn("WebSocket 未认证，关闭连接: {}", session.getId());
            close(session, CloseStatus.POLICY_VIOLATION);
            return;
        }
        Long labSessionId = resolveSessionId(session);
        states.put(session.getId(), new TerminalState(SimulatedSystem.createDefault(), userId, labSessionId));
        send(session, "output", WELCOME);
        sendPrompt(session);
        log.info("终端连接建立: session={} userId={} labSession={}", session.getId(), userId, labSessionId);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        TerminalState state = states.get(session.getId());
        if (state == null) {
            return;
        }
        String input;
        try {
            JsonNode node = objectMapper.readTree(message.getPayload());
            input = node.path("text").asText();
        } catch (Exception e) {
            input = message.getPayload();
        }
        CommandResult result;
        synchronized (state) {
            result = engine.execute(input, state.system());
        }
        if (!result.output().isEmpty()) {
            send(session, "output", result.output().replace("\n", "\r\n"));
        }
        if (!input.isBlank()) {
            labService.recordOperation(state.labSessionId(), state.userId(), input,
                    result.output(), result.exitCode());
        }
        sendPrompt(session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        states.remove(session.getId());
        log.info("终端连接关闭: {} status={}", session.getId(), status);
    }

    private void sendPrompt(WebSocketSession session) {
        TerminalState state = states.get(session.getId());
        if (state != null) {
            send(session, "prompt", state.system().prompt());
        }
    }

    private void send(WebSocketSession session, String type, String text) {
        try {
            Map<String, String> payload = Map.of("type", type, "text", text);
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(payload)));
        } catch (Exception e) {
            log.warn("发送终端消息失败: {}", e.getMessage());
        }
    }

    private Long resolveUserId(WebSocketSession session) {
        String query = session.getUri() == null ? "" : session.getUri().getQuery();
        String token = queryParam(query, "token");
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            return tokenProvider.getUserId(token);
        } catch (Exception e) {
            return null;
        }
    }

    private Long resolveSessionId(WebSocketSession session) {
        String query = session.getUri() == null ? "" : session.getUri().getQuery();
        String value = queryParam(query, "sessionId");
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String queryParam(String query, String key) {
        if (query == null) {
            return null;
        }
        for (String pair : query.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0 && pair.substring(0, idx).equals(key)) {
                return pair.substring(idx + 1);
            }
        }
        return null;
    }

    private void close(WebSocketSession session, CloseStatus status) {
        try {
            session.close(status);
        } catch (Exception ignored) {
            // 忽略关闭异常
        }
    }

    private record TerminalState(SimulatedSystem system, Long userId, Long labSessionId) {
    }
}
