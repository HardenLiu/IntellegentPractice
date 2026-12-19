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
    private List<String> loginStack = new ArrayList<>();
    private MysqlState mysql = new MysqlState();
    private DockerState docker = new DockerState();
    private NetworkTopology topology = new NetworkTopology();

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
            case "mysql-server" -> buildMysqlServer(s);
            case "java-server" -> buildJavaServer(s);
            case "docker-host" -> buildDockerHost(s);
            case "hospital" -> buildHospital(s);
            case "network-lab" -> buildNetworkLab(s);
            default -> buildHis(s);
        }
        seedTopologyDns(s);
        s.startInitialServices();
        return s;
    }

    /** 拓扑设备名写入 DNS，使 nslookup / ping 能解析实验里的设备名。 */
    private static void seedTopologyDns(SimulatedSystem s) {
        for (NetworkTopology.Device d : s.topology.getDevices()) {
            s.network.getDnsRecords().putIfAbsent(d.getName(), d.getIp());
        }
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

        // root 用户家目录 /root
        VfsNode rootHome = VfsNode.dir("root", "root", "root", 0700);
        rootHome.addChild(VfsNode.file(".bashrc", "# ~/.bashrc for root\n", "root", "root", 0644));
        root.addChild(rootHome);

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
        service(s, "lis-service", "LIS 检验业务系统", List.of("lis-service"), List.of(8081), List.of("interface-service"), 5.0, 700);
        service(s, "interface-service", "检验数据接口服务", List.of("interface-service"), List.of(8082), List.of(), 3.0, 400);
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
        opt.addChild(VfsNode.dir("images", "medops", "medops", 0755));

        service(s, "ssh", "OpenSSH server", List.of("sshd"), List.of(22), List.of(), 0.2, 8);
        service(s, "nginx", "HTTP reverse proxy", List.of("nginx: master"), List.of(80), List.of(), 0.5, 16);
        service(s, "pacs-service", "PACS 影像业务系统", List.of("pacs-service"), List.of(8083), List.of("storage-service"), 5.0, 800);
        service(s, "dicom-service", "DICOM 影像传输服务", List.of("dicom-service"), List.of(11112), List.of(), 4.0, 500);
        service(s, "storage-service", "影像存储服务", List.of("storage-service"), List.of(8084), List.of(), 3.0, 400);
        service(s, "cron", "Job scheduler", List.of("cron"), List.of(), List.of(), 0.1, 4);

        resources(s, 4, 8192, 512000, 3.0, 900, 50000);
        network(s, "pacs-server", "192.168.10.30");
    }

    private static void buildMysqlServer(SimulatedSystem s) {
        s.root = commonRoot("mysql-server");
        VfsNode etc = s.root.child("etc");
        etc.addChild(VfsNode.file("my.cnf", "[mysqld]\nport=3306\ndatadir=/var/lib/mysql\n", 0644));
        service(s, "ssh", "OpenSSH server", List.of("sshd"), List.of(22), List.of(), 0.2, 8);
        service(s, "mysql", "MySQL database", List.of("mysqld"), List.of(3306), List.of(), 4.0, 600);
        service(s, "cron", "Job scheduler", List.of("cron"), List.of(), List.of(), 0.1, 4);
        resources(s, 2, 4096, 40960, 4.0, 600, 8000);
        network(s, "mysql-server", "192.168.10.40");
        seedMysql(s);
    }

    private static void buildJavaServer(SimulatedSystem s) {
        s.root = commonRoot("java-server");
        addAppDir(s, "app", "his-app.jar");
        VfsNode opt = s.root.child("opt");
        VfsNode app = opt.child("app");
        app.addChild(VfsNode.file("application.yml", "server:\n  port: 8080\nspring:\n  datasource:\n    url: jdbc:mysql://192.168.10.40:3306/hospital\n", 0644));
        app.addChild(VfsNode.file("old-app.jar", "<binary>\n", 0644));
        service(s, "ssh", "OpenSSH server", List.of("sshd"), List.of(22), List.of(), 0.2, 8);
        service(s, "java", "Java runtime", List.of("java"), List.of(), List.of(), 1.0, 128);
        service(s, "his-app", "Spring Boot 业务应用", List.of("his-app"), List.of(8080), List.of("mysql"), 5.0, 700);
        service(s, "cron", "Job scheduler", List.of("cron"), List.of(), List.of(), 0.1, 4);
        resources(s, 2, 4096, 40960, 4.0, 700, 6000);
        network(s, "java-server", "192.168.10.50");
    }

    private static void buildDockerHost(SimulatedSystem s) {
        s.root = commonRoot("docker-host");
        VfsNode opt = s.root.child("opt");
        VfsNode compose = VfsNode.dir("compose", 0755);
        compose.addChild(VfsNode.file("docker-compose.yml", "services:\n  web:\n    image: nginx:1.25\n    ports: [\"8080:80\"]\n  db:\n    image: mysql:8.0\n", 0644));
        opt.addChild(compose);
        service(s, "ssh", "OpenSSH server", List.of("sshd"), List.of(22), List.of(), 0.2, 8);
        service(s, "docker", "Docker engine", List.of("dockerd", "containerd"), List.of(2375), List.of(), 2.0, 200);
        service(s, "cron", "Job scheduler", List.of("cron"), List.of(), List.of(), 0.1, 4);
        resources(s, 4, 8192, 102400, 4.0, 800, 12000);
        network(s, "docker-host", "192.168.10.60");
        seedDocker(s);
    }

    private static void buildHospital(SimulatedSystem s) {
        s.root = commonRoot("hospital-core");
        service(s, "ssh", "OpenSSH server", List.of("sshd"), List.of(22), List.of(), 0.2, 8);
        service(s, "nginx", "门户网关", List.of("nginx: master"), List.of(80), List.of(), 0.5, 16);
        service(s, "mysql", "核心数据库", List.of("mysqld"), List.of(3306), List.of(), 4.0, 600);
        service(s, "his-service", "HIS 门诊住院系统", List.of("his-service"), List.of(8080), List.of("mysql"), 5.0, 800);
        service(s, "emr-service", "EMR 电子病历系统", List.of("emr-service"), List.of(8085), List.of("mysql"), 4.0, 600);
        service(s, "lis-service", "LIS 检验系统", List.of("lis-service"), List.of(8081), List.of("mysql"), 4.0, 500);
        service(s, "pacs-service", "PACS 影像系统", List.of("pacs-service"), List.of(8083), List.of("mysql"), 5.0, 700);
        service(s, "ris-service", "RIS 放射信息系统", List.of("ris-service"), List.of(8086), List.of("pacs-service"), 3.0, 400);
        service(s, "pharmacy-service", "药房系统", List.of("pharmacy-service"), List.of(8087), List.of("mysql"), 3.0, 400);
        service(s, "firewall", "医院边界防火墙", List.of("firewalld"), List.of(), List.of(), 0.5, 32);
        service(s, "cron", "Job scheduler", List.of("cron"), List.of(), List.of(), 0.1, 4);
        resources(s, 8, 16384, 204800, 8.0, 2000, 40000);
        network(s, "hospital-core", "192.168.10.70");
        seedHospitalTopology(s);
    }

    private static void buildNetworkLab(SimulatedSystem s) {
        s.root = commonRoot("network-lab");
        service(s, "ssh", "OpenSSH server", List.of("sshd"), List.of(22), List.of(), 0.2, 8);
        service(s, "web", "业务 Web 服务", List.of("nginx: worker"), List.of(8080), List.of(), 0.5, 16);
        service(s, "cron", "Job scheduler", List.of("cron"), List.of(), List.of(), 0.1, 4);
        resources(s, 2, 2048, 20480, 2.0, 300, 3000);
        network(s, "network-lab", "192.168.20.1");
        seedNetworkTopology(s);
    }

    private static void seedMysql(SimulatedSystem s) {
        MysqlState m = s.mysql;
        MysqlState.Database hospital = new MysqlState.Database();
        hospital.setName("hospital");
        MysqlState.Table patients = new MysqlState.Table();
        patients.setName("patients");
        patients.setColumns(new ArrayList<>(List.of("id", "name", "age", "department")));
        patients.getRows().add(new ArrayList<>(List.of("1", "张三", "45", "心内科")));
        patients.getRows().add(new ArrayList<>(List.of("2", "李四", "32", "骨科")));
        patients.getRows().add(new ArrayList<>(List.of("3", "王五", "28", "检验科")));
        hospital.getTables().put("patients", patients);
        MysqlState.Table orders = new MysqlState.Table();
        orders.setName("orders");
        orders.setColumns(new ArrayList<>(List.of("id", "patient_id", "doctor", "status")));
        orders.getRows().add(new ArrayList<>(List.of("1", "1", "刘医生", "已缴费")));
        orders.getRows().add(new ArrayList<>(List.of("2", "2", "陈医生", "待缴费")));
        hospital.getTables().put("orders", orders);
        m.getDatabases().put("hospital", hospital);
        MysqlState.Database his = new MysqlState.Database();
        his.setName("his");
        m.getDatabases().put("his", his);
        m.setCurrentDatabase("hospital");
    }

    private static void seedDocker(SimulatedSystem s) {
        DockerState d = s.docker;
        d.getImages().add(image("img1", "nginx", "1.25", 187));
        d.getImages().add(image("img2", "mysql", "8.0", 530));
        d.getImages().add(image("img3", "redis", "7.2", 105));
        DockerState.Container web = container("c1", "web", "nginx:1.25", "Running", "8080->80/tcp", "bridge", "nginx -g 'daemon off;'", 1.2, 15.5);
        DockerState.Container db = container("c2", "db", "mysql:8.0", "Running", "3306->3306/tcp", "bridge", "mysqld", 8.0, 320);
        DockerState.Container cache = container("c3", "cache", "redis:7.2", "Running", "6379->6379/tcp", "bridge", "redis-server", 0.5, 12);
        d.getContainers().add(web);
        d.getContainers().add(db);
        d.getContainers().add(cache);
        DockerState.Net net = new DockerState.Net();
        net.setName("bridge");
        net.setDriver("bridge");
        net.setSubnet("172.17.0.0/16");
        d.getNetworks().add(net);
        DockerState.Volume vol = new DockerState.Volume();
        vol.setName("db-data");
        vol.setMountpoint("/var/lib/docker/volumes/db-data/_data");
        d.getVolumes().add(vol);
    }

    private static DockerState.Image image(String id, String repo, String tag, long sizeMb) {
        DockerState.Image i = new DockerState.Image();
        i.setId(id);
        i.setRepository(repo);
        i.setTag(tag);
        i.setSizeMb(sizeMb);
        return i;
    }

    private static DockerState.Container container(String id, String name, String image, String status,
                                                   String ports, String network, String command, double cpu, double mem) {
        DockerState.Container c = new DockerState.Container();
        c.setId(id);
        c.setName(name);
        c.setImage(image);
        c.setStatus(status);
        c.setPorts(ports);
        c.setNetwork(network);
        c.setCommand(command);
        c.setCpuPercent(cpu);
        c.setMemMb(mem);
        return c;
    }

    private static void seedHospitalTopology(SimulatedSystem s) {
        NetworkTopology t = s.topology;
        t.getDevices().add(device("gateway", "ROUTER", "192.168.10.1", "UP", List.of("firewall")));
        t.getDevices().add(device("firewall", "FIREWALL", "192.168.10.2", "UP", List.of("gateway", "core-switch")));
        t.getDevices().add(device("core-switch", "SWITCH", "192.168.10.3", "UP", List.of("firewall", "his-server", "lis-server", "pacs-server", "db-server")));
        t.getDevices().add(device("his-server", "SERVER", "192.168.10.70", "UP", List.of("core-switch")));
        t.getDevices().add(device("lis-server", "SERVER", "192.168.10.20", "UP", List.of("core-switch")));
        t.getDevices().add(device("pacs-server", "SERVER", "192.168.10.30", "UP", List.of("core-switch")));
        t.getDevices().add(device("db-server", "SERVER", "192.168.10.40", "UP", List.of("core-switch")));
    }

    private static void seedNetworkTopology(SimulatedSystem s) {
        NetworkTopology t = s.topology;
        t.getDevices().add(device("router-1", "ROUTER", "192.168.20.1", "UP", List.of("switch-1", "switch-2")));
        t.getDevices().add(device("switch-1", "SWITCH", "192.168.20.2", "UP", List.of("router-1", "web-1", "app-1")));
        t.getDevices().add(device("switch-2", "SWITCH", "192.168.20.3", "UP", List.of("router-1", "db-1")));
        t.getDevices().add(device("web-1", "SERVER", "192.168.20.10", "UP", List.of("switch-1")));
        t.getDevices().add(device("app-1", "SERVER", "192.168.20.11", "UP", List.of("switch-1")));
        t.getDevices().add(device("db-1", "SERVER", "192.168.20.12", "UP", List.of("switch-2")));
    }

    private static NetworkTopology.Device device(String name, String type, String ip, String status, List<String> links) {
        NetworkTopology.Device d = new NetworkTopology.Device();
        d.setName(name);
        d.setType(type);
        d.setIp(ip);
        d.setStatus(status);
        d.setLinks(new ArrayList<>(links));
        return d;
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
        String segment = ip.substring(0, ip.lastIndexOf('.') + 1);
        s.network.getInterfaces().add(new VirtualNetworkManager.NetInterface("eth0", ip, "255.255.255.0", segment + "1"));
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
        for (int i = 0; i < st.getProcesses().size(); i++) {
            int port = i < st.getPorts().size() ? st.getPorts().get(i) : 0;
            processes.spawn("root", st.getCpu(), st.getMem(), st.getProcesses().get(i), port);
        }
        topology.setStatus(name, "UP");
        logs.append(name, "Started " + name + ".service.");
        for (VirtualServiceManager.ServiceState dependent : services.list()) {
            if (dependent.isRunning() && dependent.getDependsOn().contains(name)) {
                logs.append(dependent.getName(), "INFO: connection to " + name + " restored.");
            }
        }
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
        topology.setStatus(name, "DOWN");
        logs.append(name, "Stopped " + name + ".service.");
        for (VirtualServiceManager.ServiceState dependent : services.list()) {
            if (dependent.isRunning() && dependent.getDependsOn().contains(name)) {
                logs.append(dependent.getName(),
                        "ERROR: cannot connect to " + name + " (connection refused); service degraded.");
            }
        }
    }

    public void restartService(String name) {
        stopService(name);
        startService(name);
    }

    /**
     * 终止进程；若该进程属于某个服务的主进程，同步把服务标记为停止，
     * 保证「服务状态 / 监听端口 / 进程列表」三者一致。
     */
    /** 注入故障进程；日志类进程会在 /var/log 下生成持续增长的错误日志。 */
    public void spawnFaultProcess(String command, double cpu, double mem, int port) {
        processes.spawn("root", cpu, mem, command, port);
        String name = command.split("\\s+")[0];
        if (!name.contains("logger") && !name.contains("log")) {
            return;
        }
        VfsNode var = root.child("var");
        VfsNode logDir = var == null ? null : var.child("log");
        if (logDir == null || !logDir.isDirectory()) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 5000; i++) {
            sb.append("ERROR ").append(name).append(": failed to write record, retrying...\n");
        }
        logDir.addChild(VfsNode.file(name + ".log", sb.toString(), 0644));
        logs.append(name, "ERROR: log volume growing rapidly, see /var/log/" + name + ".log");
    }

    public boolean killProcess(int pid) {
        SimProcess target = processes.getProcesses().stream()
                .filter(p -> p.pid() == pid).findFirst().orElse(null);
        if (target == null) {
            return false;
        }
        processes.kill(pid);
        for (VirtualServiceManager.ServiceState st : services.list()) {
            if (st.isRunning() && st.getProcesses().stream().anyMatch(p -> p.equals(target.command()))) {
                st.setRunning(false);
                topology.setStatus(st.getName(), "DOWN");
                logs.append(st.getName(), "Main process " + pid + " terminated; unit marked inactive.");
            }
        }
        return true;
    }

    /** su 之前记录来源用户与工作目录，供 exit 切回。 */
    public void pushLogin() {
        loginStack.add(users.getCurrentUser() + '\u0000' + cwd);
    }

    public boolean popLogin() {
        if (loginStack.isEmpty()) {
            return false;
        }
        String entry = loginStack.remove(loginStack.size() - 1);
        int sep = entry.indexOf('\u0000');
        users.setCurrentUser(entry.substring(0, sep));
        setCwd(entry.substring(sep + 1));
        return true;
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
        List<Integer> ports = new ArrayList<>(services.listeningPorts());
        for (SimProcess p : processes.getProcesses()) {
            if (p.port() > 0 && !ports.contains(p.port())) {
                ports.add(p.port());
            }
        }
        ports.sort(Integer::compareTo);
        return ports;
    }

    /** 目标主机是否可达：拓扑链路上的设备必须全部 UP。 */
    public boolean isHostReachable(String hostOrIp) {
        String localName = localTopologyName();
        if (localName == null) {
            return true;
        }
        NetworkTopology.Device target = topology.find(hostOrIp);
        if (target == null) {
            target = topology.findByIp(hostOrIp);
        }
        if (target == null) {
            return true;
        }
        return topology.reachable(localName, target.getName());
    }

    /** 本机在拓扑中的设备名（按主机名或主 IP 匹配）。 */
    private String localTopologyName() {
        NetworkTopology.Device self = topology.find(hostname());
        if (self == null) {
            self = topology.findByIp(primaryIp());
        }
        return self == null ? null : self.getName();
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
    public List<String> getLoginStack() { return loginStack; }
    public void setLoginStack(List<String> loginStack) { this.loginStack = loginStack; }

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
    public MysqlState getMysql() { return mysql; }
    public void setMysql(MysqlState mysql) { this.mysql = mysql; }
    public DockerState getDocker() { return docker; }
    public void setDocker(DockerState docker) { this.docker = docker; }
    public NetworkTopology getTopology() { return topology; }
    public void setTopology(NetworkTopology topology) { this.topology = topology; }
}
