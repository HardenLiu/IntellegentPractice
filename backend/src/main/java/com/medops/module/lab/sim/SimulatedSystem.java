package com.medops.module.lab.sim;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * 虚拟系统统一状态模型：文件系统、用户、进程、服务、资源、网络、日志。
 * 所有命令共享并修改此状态；通过 Jackson 序列化实现快照与会话持久化。
 */
public class SimulatedSystem {

    private VfsNode root;
    private String cwd = "/home/medops";
    private String environmentCode;
    private VirtualUserManager users = new VirtualUserManager();
    private VirtualProcessManager processes = new VirtualProcessManager();
    private VirtualServiceManager services = new VirtualServiceManager();
    private VirtualResourceManager resources = new VirtualResourceManager();
    private VirtualNetworkManager network = new VirtualNetworkManager();
    private VirtualLogManager logs = new VirtualLogManager();
    private List<String> history = new ArrayList<>();

    public SimulatedSystem() {
    }

    // ---------------- 工厂 ----------------

    public static SimulatedSystem createDefault() {
        return create("his-server");
    }

    public static SimulatedSystem create(String environmentCode) {
        SimulatedSystem s = new SimulatedSystem();
        s.environmentCode = environmentCode;
        setupCommonUsers(s);
        switch (environmentCode) {
            case "lis-server" -> buildLis(s);
            case "pacs-server" -> buildPacs(s);
            default -> buildHis(s);
        }
        s.startInitialServices();
        return s;
    }

    private static void setupCommonUsers(SimulatedSystem s) {
        s.users.addUser(new VirtualUser("root", 0, 0, "/root", List.of("root"), true));
        s.users.addUser(new VirtualUser("medops", 1000, 1000, "/home/medops", List.of("medops", "sudo"), true));
        s.users.addUser(new VirtualUser("operator", 1001, 1001, "/home/operator", List.of("operator"), false));
        s.users.setCurrentUser("medops");
    }

    /** 基础目录结构（三台服务器共用）。 */
    private static VfsNode commonRoot(String hostname) {
        VfsNode root = VfsNode.dir("/", 0755);
        VfsNode etc = VfsNode.dir("etc", 0755);
        etc.addChild(VfsNode.file("hostname", hostname + "\n", 0644));
        etc.addChild(VfsNode.file("hosts", "127.0.0.1 localhost\n192.168.10.10 his-server\n192.168.10.20 lis-server\n192.168.10.30 pacs-server\n", 0644));
        etc.addChild(VfsNode.file("passwd", "root:x:0:0:root:/root:/bin/bash\nmedops:x:1000:1000::/home/medops:/bin/bash\noperator:x:1001:1001::/home/operator:/bin/bash\n", 0644));
        etc.addChild(VfsNode.file("group", "root:x:0:\nsudo:x:27:medops\nmedops:x:1000:\noperator:x:1001:\n", 0644));
        root.addChild(etc);

        VfsNode var = VfsNode.dir("var", 0755);
        VfsNode log = VfsNode.dir("log", 0755);
        log.addChild(VfsNode.file("syslog", "Dec 17 09:00:00 " + hostname + " systemd[1]: Startup finished.\n", 0644));
        VfsNode nginxLog = VfsNode.dir("nginx", 0755);
        nginxLog.addChild(VfsNode.file("access.log", "", 0644));
        nginxLog.addChild(VfsNode.file("error.log", "", 0644));
        log.addChild(nginxLog);
        var.addChild(log);
        var.addChild(VfsNode.dir("lib", 0755));
        root.addChild(var);

        VfsNode home = VfsNode.dir("home", 0755);
        VfsNode medopsHome = VfsNode.dir("medops", "medops", "medops", 0750);
        medopsHome.addChild(VfsNode.file("readme.txt", "欢迎来到 " + hostname + " 模拟服务器。\n尝试 help 查看可用命令，开始你的运维之旅。\n", "medops", "medops", 0644));
        medopsHome.addChild(VfsNode.file("secret.txt", "这是一份仅 medops 可读的机密文件（0600）。\n", "medops", "medops", 0600));
        medopsHome.addChild(VfsNode.dir("scripts", "medops", "medops", 0750));
        home.addChild(medopsHome);
        VfsNode operatorHome = VfsNode.dir("operator", "operator", "operator", 0750);
        operatorHome.addChild(VfsNode.file("readme.txt", "operator 用户主目录。\n", "operator", "operator", 0644));
        home.addChild(operatorHome);
        root.addChild(home);

        VfsNode opt = VfsNode.dir("opt", 0755);
        root.addChild(opt);
        root.addChild(VfsNode.dir("tmp", 01777));
        root.addChild(VfsNode.dir("usr", 0755));
        root.addChild(VfsNode.dir("bin", 0755));
        root.addChild(VfsNode.dir("proc", 0555));
        return root;
    }

    private static void addAppDir(SimulatedSystem s, String appName, String jarName) {
        VfsNode opt = s.root.child("opt");
        VfsNode app = VfsNode.dir(appName, 0755);
        app.addChild(VfsNode.file(jarName, "<binary>\n", 0644));
        VfsNode appLogs = VfsNode.dir("logs", 0755);
        appLogs.addChild(VfsNode.file(appName + ".log", "", 0644));
        app.addChild(appLogs);
        opt.addChild(app);
    }

    private static void buildHis(SimulatedSystem s) {
        s.root = commonRoot("his-server");
        addAppDir(s, "his", "his-service.jar");
        VfsNode var = s.root.child("var");
        VfsNode varLib = var.child("lib");
        varLib.addChild(VfsNode.dir("mysql", "mysql", "mysql", 0750));
        VfsNode mysqlLog = VfsNode.dir("mysql", 0755);
        mysqlLog.addChild(VfsNode.file("error.log", "2026-12-17T09:00:00 [Note] mysqld: ready for connections.\n", 0644));
        var.child("log").addChild(mysqlLog);
        VfsNode etc = s.root.child("etc");
        VfsNode nginxEtc = VfsNode.dir("nginx", 0755);
        nginxEtc.addChild(VfsNode.file("nginx.conf", "server { listen 80; proxy_pass http://127.0.0.1:8080; }\n", 0644));
        etc.addChild(nginxEtc);
        etc.addChild(VfsNode.file("my.cnf", "[mysqld]\nport=3306\n", 0644));

        service(s, "ssh", "OpenSSH server", List.of("sshd"), List.of(22), List.of(), 0.2, 8);
        service(s, "nginx", "HTTP reverse proxy", List.of("nginx: master"), List.of(80), List.of(), 0.5, 16);
        service(s, "mysql", "MySQL database (his)", List.of("mysqld"), List.of(3306), List.of(), 4.0, 600);
        service(s, "java", "Java runtime", List.of("java"), List.of(), List.of(), 1.0, 128);
        service(s, "his-service", "HIS 综合业务系统", List.of("his-service"), List.of(8080), List.of("mysql"), 6.0, 900);
        service(s, "cron", "Job scheduler", List.of("cron"), List.of(), List.of(), 0.1, 4);

        resources(s, 4, 8192, 51200, 3.0, 900, 4000);
        network(s, "his-server", "192.168.10.10");
    }

    private static void buildLis(SimulatedSystem s) {
        s.root = commonRoot("lis-server");
        addAppDir(s, "lis", "lis-service.jar");
        VfsNode etc = s.root.child("etc");
        VfsNode nginxEtc = VfsNode.dir("nginx", 0755);
        nginxEtc.addChild(VfsNode.file("nginx.conf", "server { listen 80; proxy_pass http://127.0.0.1:8081; }\n", 0644));
        etc.addChild(nginxEtc);

        service(s, "ssh", "OpenSSH server", List.of("sshd"), List.of(22), List.of(), 0.2, 8);
        service(s, "nginx", "HTTP reverse proxy", List.of("nginx: master"), List.of(80), List.of(), 0.5, 16);
        service(s, "java", "Java runtime", List.of("java"), List.of(), List.of(), 1.0, 128);
        service(s, "lis-service", "LIS 检验业务系统", List.of("lis-service"), List.of(8081), List.of(), 5.0, 700);
        service(s, "interface-service", "检验数据接口服务", List.of("interface-service"), List.of(8082), List.of("lis-service"), 3.0, 400);
        service(s, "cron", "Job scheduler", List.of("cron"), List.of(), List.of(), 0.1, 4);

        resources(s, 2, 4096, 40960, 4.0, 600, 3000);
        network(s, "lis-server", "192.168.10.20");
    }

    private static void buildPacs(SimulatedSystem s) {
        s.root = commonRoot("pacs-server");
        addAppDir(s, "pacs", "pacs-service.jar");
        VfsNode etc = s.root.child("etc");
        VfsNode nginxEtc = VfsNode.dir("nginx", 0755);
        nginxEtc.addChild(VfsNode.file("nginx.conf", "server { listen 80; proxy_pass http://127.0.0.1:8083; }\n", 0644));
        etc.addChild(nginxEtc);
        VfsNode opt = s.root.child("opt");
        opt.addChild(VfsNode.dir("images", "pacs", "pacs", 0750));

        service(s, "ssh", "OpenSSH server", List.of("sshd"), List.of(22), List.of(), 0.2, 8);
        service(s, "nginx", "HTTP reverse proxy", List.of("nginx: master"), List.of(80), List.of(), 0.5, 16);
        service(s, "pacs-service", "PACS 影像业务系统", List.of("pacs-service"), List.of(8083), List.of("storage-service"), 5.0, 800);
        service(s, "dicom-service", "DICOM 影像传输服务", List.of("dicom-service"), List.of(11112), List.of(), 4.0, 500);
        service(s, "storage-service", "影像存储服务", List.of("storage-service"), List.of(8084), List.of(), 3.0, 400);
        service(s, "cron", "Job scheduler", List.of("cron"), List.of(), List.of(), 0.1, 4);

        resources(s, 4, 8192, 512000, 3.0, 900, 50000);
        network(s, "pacs-server", "192.168.10.30");
    }

    private static void service(SimulatedSystem s, String name, String desc, List<String> procs,
                                List<Integer> ports, List<String> deps, double cpu, double mem) {
        VirtualServiceManager.ServiceState st = new VirtualServiceManager.ServiceState(name, desc);
        st.setProcesses(new ArrayList<>(procs));
        st.setPorts(new ArrayList<>(ports));
        st.setDependsOn(new ArrayList<>(deps));
        st.setCpu(cpu);
        st.setMem(mem);
        st.setEnabled(true);
        s.services.register(st);
    }

    private static void resources(SimulatedSystem s, int cpu, double memTotalMb, long diskTotalMb,
                                  double baseCpu, double baseMem, long baseDisk) {
        s.resources.setCpuCount(cpu);
        s.resources.setMemTotalMb(memTotalMb);
        s.resources.setDiskTotalMb(diskTotalMb);
        s.resources.setBaseCpuPercent(baseCpu);
        s.resources.setBaseMemMb(baseMem);
        s.resources.setBaseDiskMb(baseDisk);
    }

    private static void network(SimulatedSystem s, String hostname, String ip) {
        s.network.setHostname(hostname);
        s.network.getInterfaces().add(new VirtualNetworkManager.NetInterface("eth0", ip, "255.255.255.0", "192.168.10.1"));
        s.network.getDnsRecords().put(hostname, ip);
        s.network.getDnsRecords().put("his-server", "192.168.10.10");
        s.network.getDnsRecords().put("lis-server", "192.168.10.20");
        s.network.getDnsRecords().put("pacs-server", "192.168.10.30");
        s.network.getDnsRecords().put("www.hospital.local", "192.168.10.10");
        s.network.getHosts().put("his-server", "192.168.10.10");
        s.network.getHosts().put("lis-server", "192.168.10.20");
        s.network.getHosts().put("pacs-server", "192.168.10.30");
    }

    /** 初始启动所有 enabled 服务（默认健康态），并注入基础进程。 */
    private void startInitialServices() {
        processes.spawn("root", 0.5, 30, "/sbin/init");
        for (VirtualServiceManager.ServiceState st : services.list()) {
            if (st.isEnabled()) {
                startService(st.getName());
            }
        }
        logs.append("systemd", "Reached target Multi-User System.");
    }

    // ---------------- 路径导航 ----------------

    public String absolute(String path) {
        if (path == null || path.isBlank()) {
            return cwd;
        }
        Deque<String> stack = new ArrayDeque<>();
        if (!path.startsWith("/")) {
            for (String p : cwd.split("/")) {
                if (!p.isEmpty()) {
                    stack.addLast(p);
                }
            }
        }
        for (String p : path.split("/")) {
            if (p.isEmpty() || ".".equals(p)) {
                continue;
            }
            if ("..".equals(p)) {
                if (!stack.isEmpty()) {
                    stack.pollLast();
                }
            } else {
                stack.addLast(p);
            }
        }
        if (stack.isEmpty()) {
            return "/";
        }
        StringBuilder sb = new StringBuilder();
        for (String p : stack) {
            sb.append('/').append(p);
        }
        return sb.toString();
    }

    public VfsNode resolve(String path) {
        String abs = absolute(path);
        if ("/".equals(abs)) {
            return root;
        }
        VfsNode node = root;
        for (String p : abs.substring(1).split("/")) {
            if (node == null || !node.isDirectory()) {
                return null;
            }
            node = node.child(p);
        }
        return node;
    }

    public String parent(String path) {
        String abs = absolute(path);
        int idx = abs.lastIndexOf('/');
        if (idx <= 0) {
            return "/";
        }
        return abs.substring(0, idx);
    }

    public String basename(String path) {
        String abs = absolute(path);
        if ("/".equals(abs)) {
            return "/";
        }
        int idx = abs.lastIndexOf('/');
        return abs.substring(idx + 1);
    }

    public String joinPath(String parent, String child) {
        if ("/".equals(parent)) {
            return "/" + child;
        }
        return parent + "/" + child;
    }

    // ---------------- 权限 ----------------

    public boolean isRoot() {
        return "root".equals(currentUser());
    }

    public String currentUser() {
        return users.getCurrentUser();
    }

    public boolean canRead(VfsNode n) {
        if (n == null || isRoot()) {
            return true;
        }
        VirtualUser u = users.current();
        if (n.getOwner().equals(u.name())) {
            return (n.getMode() & 0400) != 0;
        }
        if (u.inGroup(n.getGroup())) {
            return (n.getMode() & 0040) != 0;
        }
        return (n.getMode() & 0004) != 0;
    }

    public boolean canWrite(VfsNode n) {
        if (n == null || isRoot()) {
            return true;
        }
        VirtualUser u = users.current();
        if (n.getOwner().equals(u.name())) {
            return (n.getMode() & 0200) != 0;
        }
        if (u.inGroup(n.getGroup())) {
            return (n.getMode() & 0020) != 0;
        }
        return (n.getMode() & 0002) != 0;
    }

    public boolean canExecute(VfsNode n) {
        if (n == null || isRoot()) {
            return true;
        }
        VirtualUser u = users.current();
        if (n.getOwner().equals(u.name())) {
            return (n.getMode() & 0100) != 0;
        }
        if (u.inGroup(n.getGroup())) {
            return (n.getMode() & 0010) != 0;
        }
        return (n.getMode() & 0001) != 0;
    }

    // ---------------- 服务编排（服务 -> 进程 -> 端口 -> 日志 联动） ----------------

    public void startService(String name) {
        VirtualServiceManager.ServiceState st = services.state(name);
        if (st == null || st.isRunning()) {
            return;
        }
        st.setRunning(true);
        for (String pattern : st.getProcesses()) {
            processes.spawn("root", st.getCpu(), st.getMem(), pattern);
        }
        logs.append(name, "Started " + name + ".service.");
    }

    public void stopService(String name) {
        VirtualServiceManager.ServiceState st = services.state(name);
        if (st == null || !st.isRunning()) {
            return;
        }
        st.setRunning(false);
        for (String pattern : st.getProcesses()) {
            processes.killByPattern(pattern);
        }
        logs.append(name, "Stopped " + name + ".service.");
    }

    public void restartService(String name) {
        stopService(name);
        startService(name);
    }

    public boolean isServiceActive(String name) {
        return services.isActive(name);
    }

    public String serviceHealth(String name) {
        return services.health(name);
    }

    // ---------------- 资源 ----------------

    public double cpuUsagePercent() {
        return Math.min(100.0, resources.getBaseCpuPercent() + processes.totalCpu());
    }

    public double memUsedMb() {
        return resources.getBaseMemMb() + processes.totalMem();
    }

    public double memTotalMb() {
        return resources.getMemTotalMb();
    }

    public long diskUsedMb() {
        return resources.getBaseDiskMb() + totalFileBytes() / (1024L * 1024L);
    }

    public long diskTotalMb() {
        return resources.getDiskTotalMb();
    }

    private long totalFileBytes() {
        return sumSizes(root);
    }

    private long sumSizes(VfsNode n) {
        long total = n.size();
        if (n.isDirectory()) {
            for (VfsNode c : n.getChildren().values()) {
                total += sumSizes(c);
            }
        }
        return total;
    }

    // ---------------- 网络 ----------------

    public List<Integer> listeningPorts() {
        return services.listeningPorts();
    }

    public String resolveHost(String host) {
        return network.resolve(host);
    }

    public String primaryIp() {
        return network.primaryIp();
    }

    public String hostname() {
        return network.getHostname();
    }

    // ---------------- 命令历史 ----------------

    public void recordHistory(String line) {
        history.add(line);
        if (history.size() > 200) {
            history.remove(0);
        }
    }

    public List<String> getHistory() { return history; }
    public void setHistory(List<String> history) { this.history = history; }

    // ---------------- getters / setters（Jackson） ----------------

    public VfsNode getRoot() { return root; }
    public void setRoot(VfsNode root) { this.root = root; }
    public String getCwd() { return cwd; }
    public void setCwd(String cwd) { this.cwd = cwd; }
    public String getEnvironmentCode() { return environmentCode; }
    public void setEnvironmentCode(String environmentCode) { this.environmentCode = environmentCode; }
    public VirtualUserManager getUsers() { return users; }
    public void setUsers(VirtualUserManager users) { this.users = users; }
    public VirtualProcessManager getProcesses() { return processes; }
    public void setProcesses(VirtualProcessManager processes) { this.processes = processes; }
    public VirtualServiceManager getServices() { return services; }
    public void setServices(VirtualServiceManager services) { this.services = services; }
    public VirtualResourceManager getResources() { return resources; }
    public void setResources(VirtualResourceManager resources) { this.resources = resources; }
    public VirtualNetworkManager getNetwork() { return network; }
    public void setNetwork(VirtualNetworkManager network) { this.network = network; }
    public VirtualLogManager getLogs() { return logs; }
    public void setLogs(VirtualLogManager logs) { this.logs = logs; }
}
