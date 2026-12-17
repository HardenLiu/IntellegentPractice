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
 * 状态由 {@link LabService} 的会话级存储提供（支持断线重连）；命令仅由
 * {@link LinuxCommandEngine} 解释，绝不执行宿主机 Shell。
 */
@Slf4j
@Component
public class TerminalWebSocketHandler extends TextWebSocketHandler {

    private static final String WELCOME = "欢迎使用 MedOps Lab 模拟 Linux 终端。\r\n"
            + "（仅运行受限模拟命令，不执行宿主机 Shell）\r\n"
            + "输入 help 查看可用命令，clear 清屏，exit 退出。\r\n";

    private static final int MAX_COMMAND_LENGTH = 1024;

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
        SimulatedSystem system = resolveSystem(userId, labSessionId);
        if (system == null) {
            system = SimulatedSystem.createDefault();
        }
        states.put(session.getId(), new TerminalState(system, userId, labSessionId));
        send(session, "output", WELCOME);
        send(session, "prompt", prompt(system));
        log.info("终端连接建立: ws={} userId={} labSession={}", session.getId(), userId, labSessionId);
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
        if (input == null) {
            input = "";
        }
        String trimmed = input.trim();
        if (trimmed.equals("clear")) {
            send(session, "clear", "");
            return;
        }
        if (trimmed.equals("exit") || trimmed.equals("logout")) {
            send(session, "output", "bye\r\n");
            close(session, CloseStatus.NORMAL);
            return;
        }
        if (trimmed.length() > MAX_COMMAND_LENGTH) {
            send(session, "output", "bash: command too long (max " + MAX_COMMAND_LENGTH + ")\r\n");
            send(session, "prompt", prompt(state.system()));
            return;
        }
        CommandResult result;
        synchronized (state) {
            result = engine.execute(input, state.system());
        }
        if (!result.output().isEmpty()) {
            send(session, "output", result.output().replace("\n", "\r\n"));
        }
        if (!trimmed.isBlank()) {
            labService.recordOperation(state.labSessionId(), state.userId(), trimmed,
                    result.output(), result.exitCode());
        }
        send(session, "prompt", prompt(state.system()));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        TerminalState state = states.remove(session.getId());
        if (state != null && state.labSessionId() != null) {
            // 断线时持久化状态，保证重连后状态一致
            try {
                labService.saveState(state.userId(), state.labSessionId());
            } catch (Exception e) {
                log.warn("持久化会话状态失败: {}", e.getMessage());
            }
        }
        log.info("终端连接关闭: {} status={}", session.getId(), status);
    }

    private SimulatedSystem resolveSystem(Long userId, Long labSessionId) {
        if (labSessionId == null) {
            return null;
        }
        try {
            return labService.getSessionState(userId, labSessionId);
        } catch (Exception e) {
            return null;
        }
    }

    private String prompt(SimulatedSystem sys) {
        String user = sys.currentUser();
        String host = sys.hostname();
        String cwd = sys.getCwd();
        String home = "/home/" + user;
        String display = cwd.equals(home) ? "~" : cwd;
        String end = "root".equals(user) ? "# " : "$ ";
        return user + "@" + host + ":" + display + end;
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
