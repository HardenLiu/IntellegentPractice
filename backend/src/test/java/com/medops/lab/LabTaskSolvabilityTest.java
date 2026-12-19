package com.medops.lab;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medops.entity.LabEnvironment;
import com.medops.entity.LabTask;
import com.medops.mapper.LabEnvironmentMapper;
import com.medops.mapper.LabTaskMapper;
import com.medops.module.lab.ConditionEvaluator;
import com.medops.module.lab.FaultInjector;
import com.medops.module.lab.sim.CommandResult;
import com.medops.module.lab.sim.LinuxCommandEngine;
import com.medops.module.lab.sim.SimProcess;
import com.medops.module.lab.sim.SimulatedSystem;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 任务可解性回归测试：数据库里的每个实验任务都必须满足
 * 1) 描述里的故障真实存在（注入生效、目标状态初始未达成）；
 * 2) 按任务文档给出的流程操作后，目标状态能全部达成；
 * 3) 文档命令在对应环境里真实可执行。
 * 防止再次出现「描述里有、实际不存在」的任务。
 */
@SpringBootTest
@ActiveProfiles("test")
class LabTaskSolvabilityTest {

    @Autowired
    private LabTaskMapper taskMapper;
    @Autowired
    private LabEnvironmentMapper environmentMapper;
    @Autowired
    private ObjectMapper objectMapper;

    private final LinuxCommandEngine engine = new LinuxCommandEngine();

    /** 任务标题 -> 修复流程（取自任务文档 solution / expected_commands 的可执行形式）。 */
    private record Plan(String pidPattern, List<String> commands) {
    }

    private static final Map<String, Plan> PLANS = new LinkedHashMap<>();

    /** 故障未修复时，探测命令输出里应出现的现象关键字（与任务 symptom 描述对应）。 */
    private static final List<String> SYMPTOM_OUTPUTS = List.of(
            "Connection refused", "Destination Host Unreachable", "already in use", "Permission denied");

    static {
        // his-server
        PLANS.put("Linux 文件系统基础操作", new Plan(null, List.of("mkdir ops")));
        PLANS.put("用户和用户组管理", new Plan(null,
                List.of("whoami", "id", "groups", "su operator", "whoami", "exit", "whoami")));
        PLANS.put("文件权限故障排查", new Plan(null, List.of("sudo cat /opt/his/config.txt",
                "sudo chmod 644 /opt/his/config.txt", "cat /opt/his/config.txt")));
        PLANS.put("系统日志分析", new Plan(null, List.of("journalctl -u mysql",
                "cat /var/log/mysql/error.log", "journalctl -u nginx")));
        PLANS.put("CPU 高负载排查", new Plan("stress", List.of("top", "ps aux", "kill <PID>", "top")));
        PLANS.put("内存不足排查", new Plan("leaky-app", List.of("free -m", "ps aux", "kill <PID>", "free -m")));
        PLANS.put("磁盘空间不足排查", new Plan(null,
                List.of("df -h", "du -sh /tmp/*", "rm /tmp/bigfile.dat", "df -h")));
        PLANS.put("Nginx 服务故障排查", new Plan(null, List.of("systemctl status nginx",
                "systemctl start nginx", "curl http://localhost")));
        PLANS.put("MySQL 服务故障排查", new Plan(null, List.of("systemctl status mysql",
                "systemctl start mysql", "ss -tulnp")));
        PLANS.put("HIS 应用无法连接数据库", new Plan(null, List.of("journalctl -u his-service",
                "systemctl start mysql", "systemctl status his-service", "curl http://localhost:8080")));
        PLANS.put("Java 进程异常排查", new Plan(null, List.of("ps aux", "systemctl status java",
                "systemctl start java", "ps aux")));
        PLANS.put("网络连接故障排查", new Plan(null, List.of("curl http://localhost", "ss -tulnp",
                "systemctl start nginx", "curl http://localhost")));
        PLANS.put("医疗业务系统综合故障排查", new Plan(null, List.of("systemctl start mysql",
                "systemctl start nginx", "systemctl status his-service")));
        // lis-server
        PLANS.put("LIS 接口服务异常", new Plan(null, List.of("systemctl status interface-service",
                "systemctl start interface-service", "systemctl status lis-service")));
        // pacs-server
        PLANS.put("PACS 影像存储空间异常", new Plan(null, List.of("df -h", "du -sh /opt/images",
                "rm /opt/images/large-study.dat", "df -h")));
        // mysql-server
        PLANS.put("数据库与表创建", new Plan(null, List.of("mysql -e \"CREATE DATABASE clinic\"",
                "mysql -e \"USE clinic; CREATE TABLE doctors (id int, name varchar(64), dept varchar(64))\"",
                "mysql -e \"SHOW TABLES\"")));
        PLANS.put("数据查询与 JOIN", new Plan(null, List.of(
                "mysql -e \"INSERT INTO patients (id,name,age,department) VALUES (4,'赵六',50,'内科')\"",
                "mysql -e \"SELECT p.name,o.doctor,o.status FROM patients p JOIN orders o ON p.id=o.patient_id\"")));
        PLANS.put("用户与授权管理", new Plan(null,
                List.of("mysql -e \"GRANT ALL ON hospital.* TO 'app_user'@'%'\"", "mysql -e \"SHOW GRANTS\"")));
        PLANS.put("数据库连接故障排查", new Plan(null, List.of("systemctl status mysql",
                "systemctl start mysql", "ss -tlnp")));
        // java-server
        PLANS.put("JAR 部署与启动", new Plan(null, List.of("ls /opt/app", "java -jar /opt/app/his-app.jar", "jps")));
        PLANS.put("端口冲突排查", new Plan("old-app", List.of("ss -tlnp", "java -jar /opt/app/his-app.jar",
                "kill <PID>", "java -jar /opt/app/his-app.jar", "ss -tlnp")));
        PLANS.put("JVM 内存与 GC 分析", new Plan("java", List.of("jps", "jstat -gc <PID>", "jmap -heap <PID>", "jstack <PID>")));
        // docker-host
        PLANS.put("容器与镜像基础", new Plan(null, List.of("docker ps", "docker images", "docker inspect web")));
        PLANS.put("容器启动与故障排查", new Plan(null, List.of("docker ps -a", "docker logs web",
                "docker start web", "docker ps")));
        PLANS.put("容器日志与资源监控", new Plan(null, List.of("docker logs web", "docker stats --no-stream")));
        PLANS.put("Docker 网络与数据卷", new Plan(null, List.of("docker network ls", "docker volume ls")));
        // hospital
        PLANS.put("HIS 系统无法访问", new Plan(null, List.of("systemctl status his-service",
                "systemctl start his-service", "curl http://localhost:8080")));
        PLANS.put("数据库连接失败", new Plan(null, List.of("systemctl status mysql",
                "systemctl start mysql", "systemctl status his-service")));
        PLANS.put("门户网关访问异常", new Plan(null, List.of("systemctl status nginx",
                "systemctl start nginx", "curl http://localhost")));
        PLANS.put("医院网络中断", new Plan(null, List.of("systemctl status firewall", "ping 192.168.10.1",
                "systemctl start firewall", "ping 192.168.10.1")));
        PLANS.put("磁盘空间不足", new Plan(null, List.of("df -h", "du -sh /tmp/*", "rm /tmp/his-archive.log", "df -h")));
        PLANS.put("Java 服务崩溃", new Plan("runaway-service", List.of("top", "ps aux", "kill <PID>", "top")));
        PLANS.put("日志暴增", new Plan("faulty-logger", List.of("ps aux", "du -sh /var/log", "kill <PID>")));
        PLANS.put("医疗系统响应缓慢", new Plan("stress", List.of("top", "kill <PID>", "top")));
        // network-lab
        PLANS.put("网络连通性诊断", new Plan(null, List.of("ping 192.168.20.1", "ping 192.168.20.12",
                "traceroute 192.168.20.12", "nslookup web-1")));
        PLANS.put("端口监听与服务连通性", new Plan(null, List.of("ss -tlnp", "systemctl status web",
                "systemctl start web", "ss -tlnp")));
    }

    @Test
    void everyTaskIsBrokenAtStartAndSolvableByDocumentedSteps() throws Exception {
        List<LabEnvironment> envs = environmentMapper.selectList(null);
        int checked = 0;
        List<String> problems = new ArrayList<>();

        for (LabEnvironment env : envs) {
            List<LabTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<LabTask>()
                    .eq(LabTask::getEnvironmentId, env.getId())
                    .orderByAsc(LabTask::getSortOrder));
            for (LabTask task : tasks) {
                String label = "[" + env.getCode() + "] " + task.getTitle();
                Plan plan = PLANS.get(task.getTitle());
                if (plan == null) {
                    problems.add(label + " 缺少修复流程定义（任务未纳入可解性核对）");
                    continue;
                }
                checked++;

                SimulatedSystem sys = SimulatedSystem.create(env.getCode());
                FaultInjector.apply(sys, task.getInitialState(), objectMapper);

                // 1) 注入必须真实生效
                problems.addAll(injectionProblems(sys, task, label));

                // 2) 有目标状态的任务，初始必须未达成（否则等于无需操作即可完成）
                List<ConditionEvaluator.ConditionResult> before =
                        ConditionEvaluator.evaluate(sys, task.getTargetState(), objectMapper);
                if (!before.isEmpty() && before.stream().allMatch(c -> c.met)) {
                    problems.add(label + " 目标状态在任务开始时已全部满足（故障未真实存在）");
                }

                // 3) 文档命令必须可执行，且执行后目标状态全部达成。
                //    故障未修复前，探测命令（curl/ping/启动应用）失败正是任务描述的现象，
                //    但失败信息必须与描述一致；其余命令一律要求成功。
                for (String raw : plan.commands()) {
                    String cmd = resolvePid(sys, plan, raw, label, problems);
                    if (cmd == null) {
                        continue;
                    }
                    CommandResult r = engine.execute(cmd, sys);
                    if (r.exitCode() == 0) {
                        continue;
                    }
                    boolean stillBroken = ConditionEvaluator.evaluate(sys, task.getTargetState(), objectMapper)
                            .stream().anyMatch(c -> !c.met);
                    boolean symptom = SYMPTOM_OUTPUTS.stream().anyMatch(r.output()::contains);
                    if (stillBroken && symptom) {
                        continue;
                    }
                    problems.add(label + " 文档命令执行失败: `" + cmd + "` → " + r.output().trim());
                }

                List<ConditionEvaluator.ConditionResult> after =
                        ConditionEvaluator.evaluate(sys, task.getTargetState(), objectMapper);
                for (ConditionEvaluator.ConditionResult c : after) {
                    if (!c.met) {
                        problems.add(label + " 按文档流程操作后仍未达成: " + c.description);
                    }
                }
            }
        }

        assertEquals(PLANS.size(), checked, "所有任务都应纳入可解性核对，实际核对 " + checked + " 个");
        assertTrue(problems.isEmpty(), "任务与环境不一致:\n" + String.join("\n", problems));
    }

    @Test
    void targetConditionsReferenceRealResources() throws Exception {
        List<LabEnvironment> envs = environmentMapper.selectList(null);
        List<String> problems = new ArrayList<>();

        for (LabEnvironment env : envs) {
            List<LabTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<LabTask>()
                    .eq(LabTask::getEnvironmentId, env.getId()));
            for (LabTask task : tasks) {
                String label = "[" + env.getCode() + "] " + task.getTitle();
                SimulatedSystem sys = SimulatedSystem.create(env.getCode());
                FaultInjector.apply(sys, task.getInitialState(), objectMapper);

                JsonNode conditions = objectMapper.readTree(
                        task.getTargetState() == null || task.getTargetState().isBlank() ? "[]" : task.getTargetState());
                for (JsonNode c : conditions) {
                    String type = c.path("type").asText();
                    switch (type) {
                        case "service", "service_health" -> {
                            String name = c.path("name").asText();
                            if (sys.getServices().state(name) == null) {
                                problems.add(label + " 目标引用不存在的服务: " + name);
                            }
                        }
                        case "port" -> {
                            int port = c.path("port").asInt();
                            boolean declared = sys.getServices().list().stream()
                                    .anyMatch(st -> st.getPorts().contains(port));
                            if (!declared && !sys.listeningPorts().contains(port)) {
                                problems.add(label + " 目标端口没有任何服务或进程声明: " + port);
                            }
                        }
                        case "docker_container" -> {
                            String name = c.path("name").asText();
                            if (sys.getDocker().findContainer(name) == null) {
                                problems.add(label + " 目标引用不存在的容器: " + name);
                            }
                        }
                        case "topology_device" -> {
                            String name = c.path("name").asText();
                            if (sys.getTopology().find(name) == null) {
                                problems.add(label + " 目标引用不存在的网络设备: " + name);
                            }
                        }
                        case "file", "file_mode", "file_content", "process",
                             "mysql_database", "mysql_table", "mysql_row", "mysql_user" -> {
                            // 这些条件的目标由学员操作后产生，是否达成由可解性测试验证
                        }
                        default -> problems.add(label + " 未知的目标条件类型: " + type);
                    }
                }
            }
        }

        assertTrue(problems.isEmpty(), "目标条件引用了不存在的资源:\n" + String.join("\n", problems));
    }

    @Test
    void switchingUserAndBackRestoresIdentity() {
        SimulatedSystem sys = SimulatedSystem.create("his-server");
        assertEquals("medops", engine.execute("whoami", sys).output().trim());
        engine.execute("su operator", sys);
        assertEquals("operator", engine.execute("whoami", sys).output().trim());
        engine.execute("exit", sys);
        assertEquals("medops", engine.execute("whoami", sys).output().trim(),
                "exit 应切回 su 之前的用户");
    }

    @Test
    void logFloodTaskReallyGrowsLogs() {
        SimulatedSystem sys = SimulatedSystem.create("hospital");
        FaultInjector.apply(sys, "[{\"op\":\"spawn_process\",\"command\":\"faulty-logger --loop\",\"cpu\":20,\"mem\":80}]",
                objectMapper);
        assertNotNull(sys.resolve("/var/log/faulty-logger.log"), "日志暴增任务应在 /var/log 下产生日志文件");
        assertTrue(engine.execute("du -sh /var/log", sys).output().contains("faulty-logger.log")
                        || sys.resolve("/var/log/faulty-logger.log").size() > 100_000,
                "日志文件应明显增长");
    }

    @Test
    void degradedServiceReports500AndConnectionRefusedLog() {
        SimulatedSystem sys = SimulatedSystem.create("his-server");
        FaultInjector.apply(sys, "[{\"op\":\"stop_service\",\"name\":\"mysql\"}]", objectMapper);
        CommandResult curl = engine.execute("curl http://localhost:8080", sys);
        assertTrue(curl.output().contains("500"), "HIS 依赖的 MySQL 停止时访问 HIS 应返回 500: " + curl.output());
        assertTrue(engine.execute("journalctl -u his-service", sys).output().contains("connection refused"),
                "HIS 日志应记录数据库连接被拒绝");
    }

    @Test
    void portConflictBlocksStartUntilOffenderIsKilled() {
        SimulatedSystem sys = SimulatedSystem.create("java-server");
        FaultInjector.apply(sys, "[{\"op\":\"stop_service\",\"name\":\"his-app\"},"
                + "{\"op\":\"spawn_process\",\"command\":\"java -jar old-app.jar\",\"cpu\":10,\"mem\":300,\"port\":8080}]",
                objectMapper);

        int offenderPid = sys.getProcesses().findByPattern("old-app").get(0).pid();
        assertTrue(engine.execute("ss -tlnp", sys).output().contains("pid=" + offenderPid),
                "ss -tlnp 应能定位占用 8080 的进程 PID");
        CommandResult failed = engine.execute("java -jar /opt/app/his-app.jar", sys);
        assertEquals(1, failed.exitCode(), "端口被占用时应用启动应失败");
        assertTrue(failed.output().contains("already in use"), failed.output());

        assertEquals(0, engine.execute("kill " + offenderPid, sys).exitCode());
        assertEquals(0, engine.execute("java -jar /opt/app/his-app.jar", sys).exitCode());
        assertTrue(sys.listeningPorts().contains(8080));
    }

    @Test
    void killingServiceMainProcessStopsServiceAndPort() {
        SimulatedSystem sys = SimulatedSystem.create("his-server");
        int pid = sys.getProcesses().findByPattern("mysqld").get(0).pid();
        assertEquals(0, engine.execute("kill " + pid, sys).exitCode());
        assertFalse(sys.isServiceActive("mysql"), "杀掉 mysqld 后 mysql 服务应标记为停止");
        assertFalse(sys.listeningPorts().contains(3306), "服务停止后端口不应再监听");
    }

    private String resolvePid(SimulatedSystem sys, Plan plan, String raw, String label, List<String> problems) {
        if (!raw.contains("<PID>")) {
            return raw;
        }
        List<SimProcess> found = sys.getProcesses().findByPattern(plan.pidPattern());
        if (found.isEmpty()) {
            problems.add(label + " 找不到可操作进程: " + plan.pidPattern());
            return null;
        }
        return raw.replace("<PID>", String.valueOf(found.get(0).pid()));
    }

    private List<String> injectionProblems(SimulatedSystem sys, LabTask task, String label) throws Exception {
        List<String> problems = new ArrayList<>();
        JsonNode arr = objectMapper.readTree(task.getInitialState() == null || task.getInitialState().isBlank()
                ? "[]" : task.getInitialState());
        for (JsonNode op : arr) {
            String kind = op.path("op").asText();
            switch (kind) {
                case "stop_service" -> {
                    String name = op.path("name").asText();
                    if (sys.getServices().state(name) == null) {
                        problems.add(label + " 注入引用不存在的服务: " + name);
                    } else if (sys.isServiceActive(name)) {
                        problems.add(label + " 注入未生效（服务仍在运行）: " + name);
                    }
                }
                case "spawn_process" -> {
                    String command = op.path("command").asText();
                    if (sys.getProcesses().findByPattern(command).isEmpty()) {
                        problems.add(label + " 注入未生效（进程不存在）: " + command);
                    }
                    int port = op.path("port").asInt(0);
                    if (port > 0 && !sys.listeningPorts().contains(port)) {
                        problems.add(label + " 注入的进程未占用端口: " + port);
                    }
                }
                case "write_file" -> {
                    String path = op.path("path").asText();
                    if (sys.resolve(path) == null) {
                        problems.add(label + " 注入的文件不存在: " + path);
                    }
                }
                case "device_down", "device_up" -> {
                    String name = op.path("name").asText();
                    if (sys.getTopology().find(name) == null) {
                        problems.add(label + " 注入引用不存在的网络设备: " + name);
                    }
                }
                case "docker_stop" -> {
                    String name = op.path("name").asText();
                    var container = sys.getDocker().findContainer(name);
                    if (container == null) {
                        problems.add(label + " 注入引用不存在的容器: " + name);
                    } else if (!"Exited".equals(container.getStatus())) {
                        problems.add(label + " 注入未生效（容器仍在运行）: " + name);
                    }
                }
                case "mysql_drop_database" -> {
                    String name = op.path("name").asText();
                    if (sys.getMysql().database(name) != null) {
                        problems.add(label + " 注入未生效（数据库仍存在）: " + name);
                    }
                }
                default -> problems.add(label + " 未知的注入操作: " + kind);
            }
        }
        return problems;
    }
}
