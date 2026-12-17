package com.medops.module.lab.sim;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Docker 模拟状态：镜像/容器/网络/数据卷（仅模拟，不操作真实 Docker 引擎）。
 */
@Data
@NoArgsConstructor
public class DockerState {

    private List<Image> images = new ArrayList<>();
    private List<Container> containers = new ArrayList<>();
    private List<Net> networks = new ArrayList<>();
    private List<Volume> volumes = new ArrayList<>();
    private int nextContainerId = 1;

    @Data
    @NoArgsConstructor
    public static class Image {
        private String id;
        private String repository;
        private String tag;
        private long sizeMb;
    }

    @Data
    @NoArgsConstructor
    public static class Container {
        private String id;
        private String name;
        private String image;
        private String status; // Running / Exited / Created
        private String ports;  // "8080->80/tcp"
        private String network;
        private String command;
        private double cpuPercent;
        private double memMb;
    }

    @Data
    @NoArgsConstructor
    public static class Net {
        private String name;
        private String driver;
        private String subnet;
    }

    @Data
    @NoArgsConstructor
    public static class Volume {
        private String name;
        private String mountpoint;
    }

    public Image findImage(String repository) {
        return images.stream().filter(i -> repository.equals(i.getRepository() + ":" + i.getTag())
                || repository.equals(i.getRepository())).findFirst().orElse(null);
    }

    public Container findContainer(String nameOrId) {
        return containers.stream()
                .filter(c -> nameOrId.equals(c.getId()) || nameOrId.equals(c.getName()))
                .findFirst().orElse(null);
    }

    public List<Container> running() {
        return containers.stream().filter(c -> "Running".equals(c.getStatus())).toList();
    }
}
