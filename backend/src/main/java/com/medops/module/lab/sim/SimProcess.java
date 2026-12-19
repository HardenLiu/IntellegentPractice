package com.medops.module.lab.sim;

/**
 * 模拟进程信息。port > 0 表示该进程监听该端口（用于 ss/netstat 展示端口归属与端口冲突故障）。
 */
public record SimProcess(int pid, String user, double cpu, double mem, String command, int port) {

    public SimProcess(int pid, String user, double cpu, double mem, String command) {
        this(pid, user, cpu, mem, command, 0);
    }
}
