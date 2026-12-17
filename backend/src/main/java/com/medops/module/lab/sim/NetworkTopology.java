package com.medops.module.lab.sim;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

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
}
