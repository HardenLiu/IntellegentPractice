package com.medops.module.lab.sim;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 虚拟网络管理器：网卡、DNS 记录与跨服务器主机表（仅模拟，不访问真实网络）。 */
public class VirtualNetworkManager {

    private String hostname;
    private List<NetInterface> interfaces = new ArrayList<>();
    private Map<String, String> dnsRecords = new LinkedHashMap<>();
    private Map<String, String> hosts = new LinkedHashMap<>();
    private double latencyMs = 1.0;

    public VirtualNetworkManager() {
    }

    public static class NetInterface {
        private String name;
        private String ip;
        private String netmask;
        private String gateway;
        private boolean up;

        public NetInterface() {
        }

        public NetInterface(String name, String ip, String netmask, String gateway) {
            this.name = name;
            this.ip = ip;
            this.netmask = netmask;
            this.gateway = gateway;
            this.up = true;
        }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getIp() { return ip; }
        public void setIp(String ip) { this.ip = ip; }
        public String getNetmask() { return netmask; }
        public void setNetmask(String netmask) { this.netmask = netmask; }
        public String getGateway() { return gateway; }
        public void setGateway(String gateway) { this.gateway = gateway; }
        public boolean isUp() { return up; }
        public void setUp(boolean up) { this.up = up; }
    }

    /** 解析主机名（先查跨服务器主机表，再查 DNS 记录）。 */
    public String resolve(String host) {
        String ip = hosts.get(host);
        if (ip != null) {
            return ip;
        }
        return dnsRecords.get(host);
    }

    public String primaryIp() {
        for (NetInterface i : interfaces) {
            if (i.isUp()) {
                return i.getIp();
            }
        }
        return interfaces.isEmpty() ? null : interfaces.get(0).getIp();
    }

    public String getHostname() { return hostname; }
    public void setHostname(String hostname) { this.hostname = hostname; }
    public List<NetInterface> getInterfaces() { return interfaces; }
    public void setInterfaces(List<NetInterface> interfaces) { this.interfaces = interfaces; }
    public Map<String, String> getDnsRecords() { return dnsRecords; }
    public void setDnsRecords(Map<String, String> dnsRecords) { this.dnsRecords = dnsRecords; }
    public Map<String, String> getHosts() { return hosts; }
    public void setHosts(Map<String, String> hosts) { this.hosts = hosts; }
    public double getLatencyMs() { return latencyMs; }
    public void setLatencyMs(double latencyMs) { this.latencyMs = latencyMs; }
}
