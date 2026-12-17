package com.medops.lab;

import com.medops.module.lab.sim.CommandResult;
import com.medops.module.lab.sim.LinuxCommandEngine;
import com.medops.module.lab.sim.SimulatedSystem;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 扩展命令引擎单元测试：MySQL / Docker / Java 运维命令。
 */
class ExtendedCommandEngineTest {

    private final LinuxCommandEngine engine = new LinuxCommandEngine();

    private CommandResult run(SimulatedSystem sys, String cmd) {
        return engine.execute(cmd, sys);
    }

    @Test
    void mysqlSelectReturnsSeededRows() {
        SimulatedSystem sys = SimulatedSystem.create("mysql-server");
        CommandResult r = run(sys, "mysql -e \"SELECT * FROM patients\"");
        assertEquals(0, r.exitCode(), r.output());
        assertTrue(r.output().contains("张三"), r.output());
        assertTrue(r.output().contains("心内科"), r.output());
    }

    @Test
    void sqlInsertThenSelect() {
        SimulatedSystem sys = SimulatedSystem.create("mysql-server");
        run(sys, "sql INSERT INTO patients VALUES (4, '赵六', 50, '急诊科')");
        CommandResult r = run(sys, "mysql -e \"SELECT * FROM patients\"");
        assertTrue(r.output().contains("赵六"), r.output());
    }

    @Test
    void dockerPsAndImages() {
        SimulatedSystem sys = SimulatedSystem.create("docker-host");
        assertTrue(run(sys, "docker ps").output().contains("web"));
        assertTrue(run(sys, "docker images").output().contains("nginx"));
        assertTrue(run(sys, "docker ps -a").output().contains("db"));
    }

    @Test
    void jpsShowsServiceProcess() {
        SimulatedSystem sys = SimulatedSystem.create("his-server");
        CommandResult r = run(sys, "jps");
        assertEquals(0, r.exitCode(), r.output());
        assertTrue(r.output().contains("his-service"), r.output());
    }

    @Test
    void javaVersionAndJarStart() {
        SimulatedSystem sys = SimulatedSystem.create("java-server");
        assertTrue(run(sys, "java").output().contains("openjdk"));
        CommandResult r = run(sys, "java -jar his-app.jar");
        assertEquals(0, r.exitCode(), r.output());
        assertTrue(run(sys, "jps").output().contains("his-app.jar"));
    }
}
