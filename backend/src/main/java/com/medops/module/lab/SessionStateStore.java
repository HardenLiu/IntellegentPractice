package com.medops.module.lab;

import com.medops.module.lab.sim.SimulatedSystem;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 会话级模拟系统状态的内存存储：将状态从 WebSocket 连接解耦，支持断线重连与多服务器切换。
 */
@Component
public class SessionStateStore {

    private final Map<Long, SimulatedSystem> states = new ConcurrentHashMap<>();

    public SimulatedSystem get(Long sessionId) {
        return states.get(sessionId);
    }

    public void put(Long sessionId, SimulatedSystem system) {
        states.put(sessionId, system);
    }

    public void remove(Long sessionId) {
        states.remove(sessionId);
    }

    public int size() {
        return states.size();
    }
}
