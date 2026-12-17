package com.medops.lab;

import com.medops.module.lab.sim.CommandResult;
import com.medops.module.lab.sim.LinuxCommandEngine;
import com.medops.module.lab.sim.SimulatedSystem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Linux 命令模拟引擎单元测试。
 */
class LinuxCommandEngineTest {

    private LinuxCommandEngine engine;
    private SimulatedSystem system;

    @BeforeEach
    void setUp() {
        engine = new LinuxCommandEngine();
        system = SimulatedSystem.createDefault();
    }

    private CommandResult run(String cmd) {
        return engine.execute(cmd, system);
    }

    @Test
    void pwdShowsHomeDirectory() {
        assertEquals("/home/medops", run("pwd").output());
    }

    @Test
    void lsListsHomeContents() {
        String out = run("ls").output();
        assertTrue(out.contains("readme.txt"));
        assertTrue(out.contains("scripts"));
    }

    @Test
    void lsLongFormatShowsPermissions() {
        String out = run("ls -l").output();
        assertTrue(out.contains("-rw-r--r--"));
        assertTrue(out.contains("readme.txt"));
    }

    @Test
    void cdChangesDirectoryAndPwdReflectsIt() {
        run("cd /var/log");
        assertEquals("/var/log", run("pwd").output());
        assertTrue(run("ls").output().contains("his.log"));
    }

    @Test
    void cdToNonExistentFails() {
        CommandResult r = run("cd /no/such/dir");
        assertEquals(1, r.exitCode());
        assertTrue(r.output().contains("No such file"));
    }

    @Test
    void mkdirThenRmdir() {
        run("mkdir test");
        assertTrue(run("ls").output().contains("test"));
        run("rmdir test");
        assertFalse(run("ls").output().contains("test"));
    }

    @Test
    void touchEchoAndCat() {
        run("touch a.txt");
        run("echo hello > a.txt");
        String out = run("cat a.txt").output();
        assertTrue(out.contains("hello"));
    }

    @Test
    void catMissingFileFails() {
        CommandResult r = run("cat nope.txt");
        assertEquals(1, r.exitCode());
        assertTrue(r.output().contains("No such file"));
    }

    @Test
    void echoWithDanglingRedirectFails() {
        CommandResult r = run("echo hi >");
        assertEquals(1, r.exitCode());
        assertTrue(r.output().contains("syntax error"));
    }

    @Test
    void psListsProcesses() {
        String out = run("ps aux").output();
        assertTrue(out.contains("PID"));
        assertTrue(out.contains("java"));
    }

    @Test
    void dfHumanShowsMounts() {
        String out = run("df -h").output();
        assertTrue(out.contains("/"));
        assertTrue(out.contains("G"));
    }

    @Test
    void freeShowsMemory() {
        String out = run("free -m").output();
        assertTrue(out.contains("Mem:"));
        assertTrue(out.contains("Swap:"));
    }

    @Test
    void systemctlStatusStartStop() {
        assertTrue(run("systemctl status mysql").output().contains("active (running)"));
        run("systemctl stop mysql");
        assertTrue(run("systemctl status mysql").output().contains("inactive (dead)"));
        run("systemctl start mysql");
        assertTrue(run("systemctl status mysql").output().contains("active (running)"));
    }

    @Test
    void historyRecordsCommands() {
        run("pwd");
        run("ls");
        assertTrue(run("history").output().contains("pwd"));
    }

    @Test
    void unknownCommandFails() {
        CommandResult r = run("foobar123");
        assertEquals(1, r.exitCode());
        assertTrue(r.output().contains("command not found"));
    }

    @Test
    void unameWhoamiHostname() {
        assertTrue(run("uname -a").output().contains("Linux"));
        assertEquals("medops", run("whoami").output());
        assertEquals("medops-server", run("hostname").output());
    }

    @Test
    void helpListsSupportedCommands() {
        String out = run("help").output();
        assertTrue(out.contains("systemctl"));
        assertTrue(out.contains("df"));
        assertTrue(out.contains("ps"));
    }

    @Test
    void stateIsIsolatedPerSystem() {
        // 两个独立系统互不影响
        SimulatedSystem other = SimulatedSystem.createDefault();
        run("mkdir only-here");
        assertTrue(run("ls").output().contains("only-here"));
        assertFalse(engine.execute("ls", other).output().contains("only-here"));
    }
}
