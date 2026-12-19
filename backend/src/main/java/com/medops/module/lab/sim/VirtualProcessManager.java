package com.medops.module.lab.sim;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** 虚拟进程管理器：进程派生、终止与聚合资源占用。 */
public class VirtualProcessManager {

    private List<SimProcess> processes = new ArrayList<>();
    private int nextPid = 1000;

    public VirtualProcessManager() {
    }

    public SimProcess spawn(String user, double cpu, double mem, String command) {
        return spawn(user, cpu, mem, command, 0);
    }

    public SimProcess spawn(String user, double cpu, double mem, String command, int port) {
        SimProcess p = new SimProcess(nextPid++, user, cpu, mem, command, port);
        processes.add(p);
        return p;
    }

    /** 监听指定端口的进程（没有则返回 null）。 */
    public SimProcess findByPort(int port) {
        return processes.stream().filter(p -> p.port() == port).findFirst().orElse(null);
    }

    public boolean portInUse(int port) {
        return findByPort(port) != null;
    }

    public boolean kill(int pid) {
        return processes.removeIf(p -> p.pid() == pid);
    }

    public int killByPattern(String pattern) {
        int before = processes.size();
        processes.removeIf(p -> p.command().contains(pattern));
        return before - processes.size();
    }

    public List<SimProcess> findByPattern(String pattern) {
        return processes.stream().filter(p -> p.command().contains(pattern)).collect(Collectors.toList());
    }

    public double totalCpu() {
        return processes.stream().mapToDouble(SimProcess::cpu).sum();
    }

    public double totalMem() {
        return processes.stream().mapToDouble(SimProcess::mem).sum();
    }

    public List<SimProcess> getProcesses() { return processes; }
    public void setProcesses(List<SimProcess> processes) { this.processes = processes; }
    public int getNextPid() { return nextPid; }
    public void setNextPid(int nextPid) { this.nextPid = nextPid; }
}
