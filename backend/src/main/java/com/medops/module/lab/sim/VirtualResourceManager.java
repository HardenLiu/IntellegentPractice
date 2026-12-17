package com.medops.module.lab.sim;

/** 虚拟资源管理器：CPU/内存/磁盘的静态配置与基线占用（当前用量由 SimulatedSystem 聚合计算）。 */
public class VirtualResourceManager {

    private int cpuCount;
    private double memTotalMb;
    private long diskTotalMb;
    private double baseCpuPercent;
    private double baseMemMb;
    private long baseDiskMb;

    public VirtualResourceManager() {
    }

    public int getCpuCount() { return cpuCount; }
    public void setCpuCount(int cpuCount) { this.cpuCount = cpuCount; }
    public double getMemTotalMb() { return memTotalMb; }
    public void setMemTotalMb(double memTotalMb) { this.memTotalMb = memTotalMb; }
    public long getDiskTotalMb() { return diskTotalMb; }
    public void setDiskTotalMb(long diskTotalMb) { this.diskTotalMb = diskTotalMb; }
    public double getBaseCpuPercent() { return baseCpuPercent; }
    public void setBaseCpuPercent(double baseCpuPercent) { this.baseCpuPercent = baseCpuPercent; }
    public double getBaseMemMb() { return baseMemMb; }
    public void setBaseMemMb(double baseMemMb) { this.baseMemMb = baseMemMb; }
    public long getBaseDiskMb() { return baseDiskMb; }
    public void setBaseDiskMb(long baseDiskMb) { this.baseDiskMb = baseDiskMb; }
}
