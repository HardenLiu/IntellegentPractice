package com.medops.module.lab.sim;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 网络拓扑模拟：医院/数据中心网络设备（交换机、防火墙、服务器、路由）。
 * 设备状态可与服务/系统状态关联，支撑网络实验室与虚拟医院故障演练。
 */
@Data
@NoArgsConstructor
public class NetworkTopology {

    private List<Device> devices = new ArrayList<>();

    @Data
    @NoArgsConstructor
    public static class Device {
        private String name;
        private String type;   // ROUTER / SWITCH / FIREWALL / SERVER
        private String ip;
        private String status; // UP / DOWN
        private List<String> links = new ArrayList<>(); // 相连设备名
    }

    public Device find(String name) {
        return devices.stream().filter(d -> name.equals(d.getName())).findFirst().orElse(null);
    }

    public Device findByIp(String ip) {
        return devices.stream().filter(d -> ip != null && ip.equals(d.getIp())).findFirst().orElse(null);
    }

    public void setStatus(String name, String status) {
        Device d = find(name);
        if (d != null) {
            d.setStatus(status);
        }
    }

    public boolean isUp(String name) {
        Device d = find(name);
        return d != null && "UP".equals(d.getStatus());
    }

    /** from 与 to 之间是否存在一条全部 UP 的链路；DOWN 设备视为断路。 */
    public boolean reachable(String from, String to) {
        Device start = find(from);
        Device end = find(to);
        if (start == null || end == null) {
            return true;
        }
        if (!"UP".equals(start.getStatus()) || !"UP".equals(end.getStatus())) {
            return false;
        }
        Set<String> visited = new HashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(from);
        visited.add(from);
        while (!queue.isEmpty()) {
            String current = queue.poll();
            if (current.equals(to)) {
                return true;
            }
            Device device = find(current);
            if (device == null) {
                continue;
            }
            for (String next : device.getLinks()) {
                if (visited.contains(next) || !isUp(next)) {
                    continue;
                }
                visited.add(next);
                queue.add(next);
            }
        }
        return false;
    }
}
