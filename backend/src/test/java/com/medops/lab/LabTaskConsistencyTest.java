package com.medops.lab;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medops.module.lab.FaultInjector;
import com.medops.module.lab.sim.CommandResult;
import com.medops.module.lab.sim.LinuxCommandEngine;
import com.medops.module.lab.sim.SimulatedSystem;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 任务与环境一致性回归测试：任务文档里给出的命令必须在对应环境里真实可执行，
 * 且初始故障必须能通过文档流程修复。
 */
class LabTaskConsistencyTest {

    private final LinuxCommandEngine engine = new LinuxCommandEngine();
    private final ObjectMapper objectMapper = new ObjectMapper();

    private SimulatedSystem env(String code, String initialState) {
        SimulatedSystem sys = SimulatedSystem.create(code);
        FaultInjector.apply(sys, initialState, objectMapper);
        return sys;
    }

    private CommandResult run(SimulatedSystem sys, String cmd) {
        return engine.execute(cmd, sys);
    }

    @Test
    void pacsLargeFileTaskIsSolvable() {
        SimulatedSystem sys = env("pacs-server",
                "[{\"op\":\"write_file\",\"path\":\"/opt/images/large-study.dat\",\"size_mb\":490000}]");
        assertEquals(0, run(sys, "du -sh /opt/images").exitCode());
        assertEquals(0, run(sys, "rm /opt/images/large-study.dat").exitCode());
        assertNull(sys.resolve("/opt/images/large-study.dat"));
    }

    @Test
    void hospitalNetworkOutageTaskIsSolvable() {
        SimulatedSystem sys = env("hospital",
                "[{\"op\":\"stop_service\",\"name\":\"firewall\"},{\"op\":\"device_down\",\"name\":\"firewall\"}]");
        assertEquals(1, run(sys, "ping 192.168.10.1").exitCode(), "防火墙停止时网关应不可达");
        assertEquals(0, run(sys, "systemctl start firewall").exitCode());
        assertTrue(sys.getTopology().isUp("firewall"), "恢复防火墙服务后拓扑设备应恢复 UP");
        assertEquals(0, run(sys, "ping 192.168.10.1").exitCode());
    }

    @Test
    void networkLabDiagnosisCommandsResolveDevices() {
        SimulatedSystem sys = env("network-lab", "[]");
        assertEquals(0, run(sys, "ping 192.168.20.1").exitCode());
        assertEquals(0, run(sys, "ping 192.168.20.12").exitCode());
        assertEquals(0, run(sys, "traceroute 192.168.20.12").exitCode());
        assertTrue(run(sys, "nslookup web-1").output().contains("192.168.20.10"));
    }

    @Test
    void diskFullTaskSupportsWildcardDu() {
        SimulatedSystem sys = env("his-server",
                "[{\"op\":\"write_file\",\"path\":\"/tmp/bigfile.dat\",\"size_mb\":49000}]");
        CommandResult r = run(sys, "du -sh /tmp/*");
        assertEquals(0, r.exitCode(), r.output());
        assertTrue(r.output().contains("bigfile.dat"), r.output());
    }

    @Test
    void lsLongFormatOnSingleFileShowsPermissions() {
        SimulatedSystem sys = env("his-server",
                "[{\"op\":\"write_file\",\"path\":\"/opt/his/config.txt\",\"content\":\"db.password=secret123\\n\",\"owner\":\"root\",\"mode\":600}]");
        CommandResult r = run(sys, "ls -l /opt/his/config.txt");
        assertTrue(r.output().contains("-rw-------"), r.output());
    }

    @Test
    void dockerDocumentedCommandsWork() {
        SimulatedSystem sys = env("docker-host", "[{\"op\":\"docker_stop\",\"name\":\"web\"}]");
        assertEquals(0, run(sys, "docker logs web").exitCode());
        assertEquals(0, run(sys, "docker inspect web").exitCode());
        assertEquals(0, run(sys, "docker restart web").exitCode());
        assertEquals("Running", sys.getDocker().findContainer("web").getStatus());
        assertEquals(0, run(sys, "docker stats --no-stream").exitCode());
    }

    @Test
    void documentedJoinQueryWithAliasesWorks() {
        SimulatedSystem sys = env("mysql-server", "[]");
        CommandResult r = run(sys,
                "mysql -e \"SELECT p.name,o.doctor,o.status FROM patients p JOIN orders o ON p.id=o.patient_id\"");
        assertTrue(r.output().contains("张三"), r.output());
        assertTrue(r.output().contains("刘医生"), r.output());
    }

    @Test
    void freePracticeEnvironmentsStayIndependent() {
        SimulatedSystem pacs = SimulatedSystem.create("pacs-server");
        assertNotNull(pacs.resolve("/opt/pacs/pacs-service.jar"));
        assertNull(pacs.resolve("/opt/his"));
    }
}
