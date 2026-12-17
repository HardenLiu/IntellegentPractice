package com.medops.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * WebSocket 配置。Phase2 将接入 Linux 终端模拟器。
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // 预留：/ws/terminal 供 Phase2 Linux 命令模拟器使用
        registry.addHandler(new EchoWebSocketHandler(), "/ws/terminal")
                .setAllowedOriginPatterns("*");
    }
}
