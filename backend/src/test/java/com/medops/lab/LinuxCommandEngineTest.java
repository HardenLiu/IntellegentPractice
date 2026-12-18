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
 * Linux 命令模拟引擎单元测试（文件 / 文本 / 权限 / 服务 / 资源 / 网络）。
 */
class LinuxCommandEngineTest {

    private LinuxCommandEngine engine;
    private SimulatedSystem sys;

    @BeforeEach
    void setUp() {
        engine = new LinuxCommandEngine();
        sys = SimulatedSystem.createDefault(); // his-server
    }

    private CommandResult run(String cmd) {
        return engine.execute(cmd, sys);
    }

    // ---- 文件与目录 ----

    @Test
    void pwdAndLs() {
        assertEquals("/home/medops", run("pwd").output());
        assertTrue(run("ls").output().contains("readme.txt"));
    }

    @Test
    void lsLongFormatShowsPermissions() {
        assertTrue(run("ls -l").output().contains("-rw-r--r--"));
    }

    @Test
    void cdRelativeAndAbsolute() {
        run("cd /var/log");
        assertEquals("/var/log", run("pwd").output());
        run("cd ..");
        assertEquals("/var", run("pwd").output());
        run("cd /etc");
        assertEquals("/etc", run("pwd").output());
    }

    @Test
    void cdToNonExistentFails() {
        assertEquals(1, run("cd /no/such").exitCode());
    }

    @Test
    void pathTraversalStaysAtRoot() {
        run("cd /../../../../..");
        assertEquals("/", run("pwd").output());
    }

    @Test
    void mkdirRmdirNonEmptyRule() {
        run("mkdir test");
        assertTrue(run("ls").output().contains("test"));
        run("touch test/file.txt");
        assertEquals(1, run("rmdir test").exitCode()); // 非空
        run("rm test/file.txt");
        run("rmdir test");
        assertFalse(run("ls").output().contains("test"));
    }

    @Test
    void touchEchoCatRm() {
        run("touch a.txt");
        run("echo hello world > a.txt");
        assertTrue(run("cat a.txt").output().contains("hello world"));
        run("rm a.txt");
        assertEquals(1, run("cat a.txt").exitCode());
    }

    @Test
    void cpAndMv() {
        run("echo data > src.txt");
        run("cp src.txt dst.txt");
        assertTrue(run("cat dst.txt").output().contains("data"));
        run("mv src.txt moved.txt");
        assertEquals(1, run("cat src.txt").exitCode());
        assertTrue(run("cat moved.txt").output().contains("data"));
    }

    @Test
    void findAndTree() {
        assertTrue(run("find /var/log -name '*.log'").output().contains("access.log"));
        assertTrue(run("tree /etc").output().contains("hosts"));
    }

    @Test
    void statAndFile() {
        assertTrue(run("stat /etc/hosts").output().contains("Access:"));
        assertTrue(run("file /etc/hosts").output().contains("ASCII"));
        assertTrue(run("file /opt/his").output().contains("directory"));
    }

    @Test
    void echoWithQuotes() {
        assertEquals("hello  world", run("echo 'hello  world'").output());
        assertEquals("a b c", run("echo \"a b c\"").output());
    }

    // ---- 文本处理与管道 ----

    @Test
    void grepHeadTailWc() {
        run("echo 'line1\nline2\nline3\nline4' > /tmp/lines.txt");
        assertTrue(run("grep line2 /tmp/lines.txt").output().contains("line2"));
        assertEquals("line1", run("head -n 1 /tmp/lines.txt").output().trim());
        assertEquals("line4", run("tail -n 1 /tmp/lines.txt").output().trim());
        assertTrue(run("wc -l /tmp/lines.txt").output().trim().equals("4"));
    }

    @Test
    void pipeOperations() {
        run("echo 'apple\nbanana\napple\ncherry' > /tmp/fruits.txt");
        // cat | sort | uniq -c
        String out = run("cat /tmp/fruits.txt | sort | uniq -c").output();
        assertTrue(out.contains("2 apple"));
        assertTrue(out.contains("1 banana"));
        assertTrue(out.contains("1 cherry"));
    }

    @Test
    void pipeGrepWc() {
        run("echo 'hello world\nfoo bar\nhello again' > /tmp/g.txt");
        String out = run("cat /tmp/g.txt | grep hello | wc -l").output();
        assertEquals("2", out.trim());
    }

    @Test
    void cutAndTee() {
        run("echo 'a:b:c' > /tmp/cut.txt");
        assertEquals("b", run("cut -d: -f2 /tmp/cut.txt").output().trim());
        run("echo 'x' | tee /tmp/tee.txt");
        assertTrue(run("cat /tmp/tee.txt").output().contains("x"));
    }

    @Test
    void echoDanglingRedirectFails() {
        assertEquals(1, run("echo hi >").exitCode());
    }

    // ---- 用户与权限 ----

    @Test
    void whoamiIdGroups() {
        assertEquals("medops", run("whoami").output());
        assertTrue(run("id").output().contains("uid=1000(medops)"));
        assertTrue(run("groups").output().contains("sudo"));
    }

    @Test
    void suOperatorCannotReadSecret() {
        run("su operator");
        assertEquals("operator", run("whoami").output());
        assertTrue(run("cat /home/medops/secret.txt").output().contains("Permission denied"));
    }

    @Test
    void chmodFixesPermission() {
        run("chmod 644 /home/medops/secret.txt");
        run("su operator");
        assertTrue(run("cat /home/medops/secret.txt").output().contains("机密"));
    }

    @Test
    void sudoAllowedOnlyForSudoer() {
        assertEquals("root", run("sudo whoami").output());
        run("su operator");
        assertTrue(run("sudo whoami").output().contains("not in the sudoers"));
    }

    @Test
    void chownRequiresRoot() {
        run("su operator");
        assertTrue(run("chown operator /tmp/x").output().contains("Operation not permitted")
                || run("chown operator /tmp/x").exitCode() == 1);
    }

    // ---- 服务与进程联动（场景 B） ----

    @Test
    void stopMysqlPropagatesProcessPortAndDependency() {
        assertTrue(sys.isServiceActive("mysql"));
        assertTrue(sys.listeningPorts().contains(3306));
        assertEquals("healthy", sys.serviceHealth("his-service"));

        run("systemctl stop mysql");

        assertFalse(sys.isServiceActive("mysql"));
        assertFalse(sys.listeningPorts().contains(3306));
        assertTrue(sys.getProcesses().findByPattern("mysqld").isEmpty());
        assertEquals("degraded:mysql", sys.serviceHealth("his-service"));

        run("systemctl start mysql");

        assertTrue(sys.isServiceActive("mysql"));
        assertTrue(sys.listeningPorts().contains(3306));
        assertEquals("healthy", sys.serviceHealth("his-service"));
    }

    @Test
    void killProcessReducesCpu() {
        double before = sys.cpuUsagePercent();
        sys.getProcesses().spawn("root", 90, 100, "stress --cpu 4");
        assertTrue(sys.cpuUsagePercent() > before);
        run("kill " + sys.getProcesses().findByPattern("stress").get(0).pid());
        assertFalse(sys.cpuUsagePercent() > before + 50);
    }

    @Test
    void systemctlStatusOutput() {
        assertTrue(run("systemctl status mysql").output().contains("active (running)"));
        run("systemctl stop nginx");
        assertTrue(run("systemctl status nginx").output().contains("inactive (dead)"));
    }

    // ---- 资源 ----

    @Test
    void resourceCommands() {
        assertTrue(run("free -m").output().contains("Mem:"));
        assertTrue(run("df -h").output().contains("/"));
        assertTrue(run("top").output().contains("PID"));
        assertTrue(run("ps aux").output().contains("mysqld"));
        assertTrue(run("lscpu").output().contains("CPU(s):"));
        assertTrue(run("lsblk").output().contains("sda"));
        assertTrue(run("uname -a").output().contains("Linux"));
        assertTrue(run("uptime").output().contains("load average"));
        assertTrue(run("hostname").output().contains("his-server"));
        assertTrue(run("vmstat").output().contains("us sy id"));
    }

    // ---- 网络 ----

    @Test
    void networkCommands() {
        assertTrue(run("ip addr").output().contains("192.168.10.10"));
        assertTrue(run("ss -tulnp").output().contains("3306"));
        assertTrue(run("nslookup lis-server").output().contains("192.168.10.20"));
        assertTrue(run("ping his-server").output().contains("0% packet loss"));
        assertTrue(run("netstat -tulnp").output().contains("LISTEN"));
    }

    @Test
    void curlReflectsNginxState() {
        assertEquals(0, run("curl http://localhost").exitCode());
        run("systemctl stop nginx");
        assertTrue(run("curl http://localhost").output().contains("Connection refused"));
        run("systemctl start nginx");
        assertEquals(0, run("curl http://localhost").exitCode());
    }

    // ---- 终端 ----

    @Test
    void helpAndHistory() {
        assertTrue(run("help").output().contains("systemctl"));
        run("pwd");
        assertTrue(run("history").output().contains("pwd"));
    }

    @Test
    void unknownCommandFails() {
        assertEquals(1, run("foobar123").exitCode());
    }

    @Test
    void suToRootThenLsWorks() {
        assertEquals(0, run("su").exitCode());
        assertEquals("/root", run("pwd").output());
        assertEquals(0, run("ls").exitCode());
    }

    @Test
    void llIsAliasForLsLongFormat() {
        assertEquals(0, run("ll").exitCode());
        assertTrue(run("ll").output().contains("-rw-r--r--"));
    }

    @Test
    void threeEnvironmentsAreIndependent() {
        SimulatedSystem lis = SimulatedSystem.create("lis-server");
        SimulatedSystem pacs = SimulatedSystem.create("pacs-server");
        assertEquals("lis-server", engine.execute("hostname", lis).output());
        assertEquals("pacs-server", engine.execute("hostname", pacs).output());
        // LIS 有 interface-service，HIS 没有
        assertTrue(lis.getServices().state("interface-service") != null);
        assertTrue(sys.getServices().state("interface-service") == null);
        // PACS 有 dicom-service
        assertTrue(pacs.getServices().state("dicom-service") != null);
    }
}
