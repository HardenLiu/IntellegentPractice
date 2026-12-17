package com.medops.module.lab.sim;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 虚拟服务管理器：服务状态、端口、进程模板与服务依赖。 */
public class VirtualServiceManager {

    private Map<String, ServiceState> services = new LinkedHashMap<>();

    public VirtualServiceManager() {
    }

    public static class ServiceState {
        private String name;
        private String description;
        private boolean running;
        private boolean enabled;
        private List<String> processes = new ArrayList<>();
        private List<Integer> ports = new ArrayList<>();
        private List<String> dependsOn = new ArrayList<>();
        private double cpu;
        private double mem;

        public ServiceState() {
        }

        public ServiceState(String name, String description) {
            this.name = name;
            this.description = description;
        }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public boolean isRunning() { return running; }
        public void setRunning(boolean running) { this.running = running; }
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public List<String> getProcesses() { return processes; }
        public void setProcesses(List<String> processes) { this.processes = processes; }
        public List<Integer> getPorts() { return ports; }
        public void setPorts(List<Integer> ports) { this.ports = ports; }
        public List<String> getDependsOn() { return dependsOn; }
        public void setDependsOn(List<String> dependsOn) { this.dependsOn = dependsOn; }
        public double getCpu() { return cpu; }
        public void setCpu(double cpu) { this.cpu = cpu; }
        public double getMem() { return mem; }
        public void setMem(double mem) { this.mem = mem; }
    }

    public void register(ServiceState s) {
        services.put(s.getName(), s);
    }

    public ServiceState state(String name) {
        return services.get(name);
    }

    public boolean isActive(String name) {
        ServiceState s = services.get(name);
        return s != null && s.isRunning();
    }

    public List<ServiceState> list() {
        return new ArrayList<>(services.values());
    }

    public List<Integer> listeningPorts() {
        List<Integer> result = new ArrayList<>();
        for (ServiceState s : services.values()) {
            if (s.isRunning()) {
                result.addAll(s.getPorts());
            }
        }
        return result;
    }

    /** 服务健康状态：stopped / degraded:<依赖> / healthy。 */
    public String health(String name) {
        ServiceState s = services.get(name);
        if (s == null) {
            return "unknown";
        }
        if (!s.isRunning()) {
            return "stopped";
        }
        for (String dep : s.getDependsOn()) {
            ServiceState d = services.get(dep);
            if (d == null || !d.isRunning()) {
                return "degraded:" + dep;
            }
        }
        return "healthy";
    }

    public Map<String, ServiceState> getServices() { return services; }
    public void setServices(Map<String, ServiceState> services) { this.services = services; }
}
