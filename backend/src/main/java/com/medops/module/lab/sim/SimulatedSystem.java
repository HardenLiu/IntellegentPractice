package com.medops.module.lab.sim;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 模拟的 Linux 系统状态（虚拟文件系统、进程、服务、资源指标）。
 * 每个终端会话对应一份独立状态，命令执行结果随状态变化。
 */
public class SimulatedSystem {

    /** 磁盘挂载点信息。 */
    public record DiskMount(String filesystem, String type, long totalMb, long usedMb, String mountPoint) {
    }

    public static final String HOME = "/home/medops";

    private final VfsNode root;
    private String cwd;
    private String previousCwd;
    private final String hostname = "medops-server";
    private final String user = "medops";

    private final List<SimProcess> processes = new ArrayList<>();
    private final Map<String, Boolean> services = new LinkedHashMap<>();
    private final List<String> history = new ArrayList<>();

    private final double cpuUsage = 23.5;
    private final String loadAverage = "0.42, 0.38, 0.35";
    private final long memTotalMb = 16384;
    private long memUsedMb = 8124;
    private final long swapTotalMb = 2048;
    private long swapUsedMb = 0;
    private final List<DiskMount> disks = new ArrayList<>();

    private SimulatedSystem(VfsNode root) {
        this.root = root;
        this.cwd = HOME;
        this.previousCwd = HOME;
    }

    public static SimulatedSystem createDefault() {
        SimulatedSystem sys = new SimulatedSystem(buildFilesystem());
        sys.initProcesses();
        sys.initServices();
        sys.initDisks();
        return sys;
    }

    // ---------- 文件系统 ----------

    private static VfsNode buildFilesystem() {
        VfsNode root = VfsNode.dir("/", 0755);

        VfsNode etc = VfsNode.dir("etc", 0755);
        etc.addChild(VfsNode.file("hosts", "127.0.0.1 localhost\n192.168.10.10 his-db\n192.168.10.11 emr-app\n", 0644));
        etc.addChild(VfsNode.file("hostname", "medops-server\n", 0644));
        VfsNode nginx = VfsNode.dir("nginx", 0755);
        nginx.addChild(VfsNode.file("nginx.conf", "user nginx;\nworker_processes 4;\n", 0644));
        etc.addChild(nginx);
        VfsNode mysql = VfsNode.dir("mysql", 0755);
        mysql.addChild(VfsNode.file("my.cnf", "[mysqld]\nslow_query_log=1\nlong_query_time=2\n", 0644));
        etc.addChild(mysql);
        root.addChild(etc);

        VfsNode home = VfsNode.dir("home", 0755);
        VfsNode medopsHome = VfsNode.dir("medops", 0700);
        medopsHome.addChild(VfsNode.file("readme.txt", "欢迎来到 MedOps Lab 模拟服务器。\n尝试 ls、cat readme.txt 开始探索。\n", 0644));
        VfsNode scripts = VfsNode.dir("scripts", 0755);
        scripts.addChild(VfsNode.file("backup.sh", "#!/bin/bash\necho \"正在备份数据库...\"\n", 0755));
        medopsHome.addChild(scripts);
        home.addChild(medopsHome);
        root.addChild(home);

        VfsNode opt = VfsNode.dir("opt", 0755);
        VfsNode his = VfsNode.dir("his", 0755);
        his.addChild(VfsNode.file("app.jar", "<binary>", 0644));
        opt.addChild(his);
        VfsNode emr = VfsNode.dir("emr", 0755);
        emr.addChild(VfsNode.file("emr-service.jar", "<binary>", 0644));
        opt.addChild(emr);
        root.addChild(opt);

        VfsNode var = VfsNode.dir("var", 0755);
        VfsNode log = VfsNode.dir("log", 0755);
        log.addChild(VfsNode.file("his.log", logLines(
                "2026-12-17 09:02:11 INFO  his-web 门诊挂号服务启动完成",
                "2026-12-17 09:03:40 INFO  his-web 挂号请求处理 142ms",
                "2026-12-17 10:15:02 WARN  his-web 数据库连接池使用率 78%",
                "2026-12-17 10:15:03 WARN  his-web 慢查询耗时 2.4s"), 0644));
        log.addChild(VfsNode.file("emr.log", logLines(
                "2026-12-17 09:02:15 INFO  emr-service 电子病历服务已就绪",
                "2026-12-17 10:20:11 ERROR emr-service 病历归档失败，重试中",
                "2026-12-17 10:20:12 INFO  emr-service 重试成功，病历已归档"), 0644));
        log.addChild(VfsNode.file("mysql.log", logLines(
                "2026-12-17 08:55:00 [Note] /usr/sbin/mysqld: ready for connections",
                "2026-12-17 10:30:00 [Warning] Aborted connection 12 to db his"), 0644));
        VfsNode nginxLog = VfsNode.dir("nginx", 0755);
        nginxLog.addChild(VfsNode.file("access.log", logLines(
                "192.168.10.20 - - [17/Dec/2026:09:01:00] \"GET /his/ HTTP/1.1\" 200 5120",
                "192.168.10.20 - - [17/Dec/2026:10:00:00] \"GET /emr/ HTTP/1.1\" 200 1024"), 0644));
        nginxLog.addChild(VfsNode.file("error.log", logLines(
                "2026/12/17 10:00:00 [notice] 1234#0: worker process ready"), 0644));
        log.addChild(nginxLog);
        var.addChild(log);
        root.addChild(var);

        root.addChild(VfsNode.dir("tmp", 01777));
        root.addChild(VfsNode.dir("bin", 0755));
        root.addChild(VfsNode.dir("usr", 0755));
        root.addChild(VfsNode.dir("proc", 0555));
        return root;
    }

    private static String logLines(String... lines) {
        return String.join("\n", lines) + "\n";
    }

    private void initProcesses() {
        processes.add(new SimProcess(1, "root", 0.0, 0.1, "/sbin/init"));
        processes.add(new SimProcess(512, "root", 0.1, 0.2, "sshd: /usr/sbin/sshd"));
        processes.add(new SimProcess(823, "mysql", 3.2, 18.4, "/usr/sbin/mysqld"));
        processes.add(new SimProcess(1042, "root", 0.3, 0.8, "nginx: master process"));
        processes.add(new SimProcess(1043, "www-data", 1.1, 1.2, "nginx: worker process"));
        processes.add(new SimProcess(1288, "medops", 12.5, 32.1, "java -jar /opt/his/app.jar"));
        processes.add(new SimProcess(1301, "medops", 6.8, 21.5, "java -jar /opt/emr/emr-service.jar"));
        processes.add(new SimProcess(1400, "root", 0.2, 0.3, "cron"));
    }

    private void initServices() {
        services.put("mysql", true);
        services.put("nginx", true);
        services.put("his-web", true);
        services.put("emr-service", true);
        services.put("pacs-service", true);
        services.put("lis-service", true);
        services.put("backup-service", false);
    }

    private void initDisks() {
        disks.add(new DiskMount("/dev/sda1", "ext4", 100 * 1024L, 45 * 1024L, "/"));
        disks.add(new DiskMount("/dev/sdb1", "ext4", 200 * 1024L, 120 * 1024L, "/var"));
    }

    // ---------- 路径解析 ----------

    public VfsNode resolve(String path) {
        String abs = absolute(path);
        if ("/".equals(abs)) {
            return root;
        }
        VfsNode current = root;
        for (String part : abs.split("/")) {
            if (part.isEmpty()) {
                continue;
            }
            current = current.getChild(part);
            if (current == null) {
                return null;
            }
        }
        return current;
    }

    public String absolute(String path) {
        String base = path.startsWith("/") ? "/" : cwd;
        String[] parts = (base + "/" + path).split("/");
        List<String> stack = new ArrayList<>();
        for (String part : parts) {
            if (part.isEmpty() || ".".equals(part)) {
                continue;
            }
            if ("..".equals(part)) {
                if (!stack.isEmpty()) {
                    stack.remove(stack.size() - 1);
                }
            } else {
                stack.add(part);
            }
        }
        return "/" + String.join("/", stack);
    }

    public String prompt() {
        String display = cwd.equals(HOME) ? "~" : cwd;
        return user + "@" + hostname + ":" + display + "$ ";
    }

    public void recordHistory(String command) {
        if (!command.isBlank()) {
            history.add(command);
        }
    }

    // ---------- 访问器 ----------

    public VfsNode getRoot() {
        return root;
    }

    public String getCwd() {
        return cwd;
    }

    public void setCwd(String cwd) {
        this.previousCwd = this.cwd;
        this.cwd = cwd;
    }

    public String getPreviousCwd() {
        return previousCwd;
    }

    public String getHostname() {
        return hostname;
    }

    public String getUser() {
        return user;
    }

    public List<SimProcess> getProcesses() {
        return processes;
    }

    public Map<String, Boolean> getServices() {
        return services;
    }

    public List<String> getHistory() {
        return history;
    }

    public double getCpuUsage() {
        return cpuUsage;
    }

    public String getLoadAverage() {
        return loadAverage;
    }

    public long getMemTotalMb() {
        return memTotalMb;
    }

    public long getMemUsedMb() {
        return memUsedMb;
    }

    public long getSwapTotalMb() {
        return swapTotalMb;
    }

    public long getSwapUsedMb() {
        return swapUsedMb;
    }

    public List<DiskMount> getDisks() {
        return disks;
    }
}
