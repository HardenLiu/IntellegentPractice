package com.medops.module.lab.sim;

/**
 * 模拟进程信息。
 */
public record SimProcess(int pid, String user, double cpu, double mem, String command) {
}
