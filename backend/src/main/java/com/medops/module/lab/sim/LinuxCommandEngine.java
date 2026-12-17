package com.medops.module.lab.sim;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Linux 命令模拟引擎：解析命令并分派到对应的模拟处理器。
 * 仅运行受限模拟命令，绝不执行宿主机 Shell。
 */
public class LinuxCommandEngine {

    @FunctionalInterface
    public interface CommandHandler {
        CommandResult execute(String[] args, SimulatedSystem sys);
    }

    private static final DateTimeFormatter LS_DATE =
            DateTimeFormatter.ofPattern("MMM dd HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("EEE MMM dd HH:mm:ss z yyyy", Locale.ENGLISH)
                    .withZone(ZoneId.of("Asia/Shanghai"));

    private final Map<String, CommandHandler> handlers = new LinkedHashMap<>();

    public LinuxCommandEngine() {
        register("pwd", this::pwd);
        register("ls", this::ls);
        register("cd", this::cd);
        register("mkdir", this::mkdir);
        register("rmdir", this::rmdir);
        register("touch", this::touch);
        register("rm", this::rm);
        register("cat", this::cat);
        register("echo", this::echo);
        register("cp", this::cp);
        register("mv", this::mv);
        register("chmod", this::chmod);
        register("ps", this::ps);
        register("top", this::top);
        register("df", this::df);
        register("free", this::free);
        register("uname", this::uname);
        register("whoami", this::whoami);
        register("hostname", this::hostname);
        register("date", this::date);
        register("history", this::history);
        register("systemctl", this::systemctl);
        register("journalctl", this::journalctl);
        register("clear", this::clear);
        register("help", this::help);
    }

    private void register(String name, CommandHandler handler) {
        handlers.put(name, handler);
    }

    public List<String> supportedCommands() {
        return new ArrayList<>(handlers.keySet());
    }

    public CommandResult execute(String commandLine, SimulatedSystem sys) {
        String trimmed = commandLine.trim();
        if (trimmed.isEmpty()) {
            return CommandResult.ok("");
        }
        sys.recordHistory(trimmed);
        List<String> tokens = tokenize(trimmed);
        String cmd = tokens.get(0);
        String[] args = tokens.subList(1, tokens.size()).toArray(new String[0]);
        CommandHandler handler = handlers.get(cmd);
        if (handler == null) {
            return CommandResult.error("bash: " + cmd + ": command not found");
        }
        return handler.execute(args, sys);
    }

    // ---------- 基础命令 ----------

    private CommandResult pwd(String[] args, SimulatedSystem sys) {
        return CommandResult.ok(sys.getCwd());
    }

    private CommandResult whoami(String[] args, SimulatedSystem sys) {
        return CommandResult.ok(sys.getUser());
    }

    private CommandResult hostname(String[] args, SimulatedSystem sys) {
        return CommandResult.ok(sys.getHostname());
    }

    private CommandResult date(String[] args, SimulatedSystem sys) {
        return CommandResult.ok(DATE_FMT.format(LocalDateTime.now()));
    }

    private CommandResult uname(String[] args, SimulatedSystem sys) {
        if (args.length == 0 || !args[0].startsWith("-")) {
            return CommandResult.ok("Linux");
        }
        String opts = args[0];
        if (opts.contains("a")) {
            return CommandResult.ok("Linux " + sys.getHostname()
                    + " 5.15.0-101-generic #101-Ubuntu SMP x86_64 GNU/Linux");
        }
        StringBuilder sb = new StringBuilder();
        if (opts.contains("s")) {
            sb.append("Linux ");
        }
        if (opts.contains("n")) {
            sb.append(sys.getHostname()).append(' ');
        }
        if (opts.contains("r")) {
            sb.append("5.15.0-101-generic ");
        }
        if (opts.contains("m")) {
            sb.append("x86_64 ");
        }
        return CommandResult.ok(sb.toString().trim());
    }

    private CommandResult clear(String[] args, SimulatedSystem sys) {
        return CommandResult.ok("");
    }

    private CommandResult help(String[] args, SimulatedSystem sys) {
        String[] names = {"pwd", "ls", "cd", "mkdir", "rmdir", "touch", "rm", "cat",
                "echo", "cp", "mv", "chmod", "ps", "top", "df", "free", "uname",
                "whoami", "hostname", "date", "history", "systemctl", "journalctl", "help", "clear"};
        String[] desc = {"显示当前目录", "列出目录内容", "切换目录", "创建目录", "删除空目录",
                "创建空文件", "删除文件/目录", "查看文件内容", "输出文本", "复制文件", "移动/重命名",
                "修改权限", "查看进程", "查看资源占用", "查看磁盘", "查看内存", "查看系统信息",
                "当前用户", "主机名", "当前时间", "命令历史", "服务管理", "查看日志", "帮助", "清屏"};
        StringBuilder sb = new StringBuilder("MedOps 模拟终端可用命令：\n");
        for (int i = 0; i < names.length; i++) {
            sb.append(String.format("  %-12s %s%n", names[i], desc[i]));
        }
        return CommandResult.ok(sb.toString());
    }

    // ---------- 文件系统命令 ----------

    private CommandResult ls(String[] args, SimulatedSystem sys) {
        boolean longFmt = false;
        boolean all = false;
        List<String> paths = new ArrayList<>();
        for (String arg : args) {
            if (arg.startsWith("-") && arg.length() > 1) {
                if (arg.contains("l")) {
                    longFmt = true;
                }
                if (arg.contains("a")) {
                    all = true;
                }
            } else {
                paths.add(arg);
            }
        }
        if (paths.isEmpty()) {
            paths.add(sys.getCwd());
        }

        StringBuilder sb = new StringBuilder();
        boolean multiple = paths.size() > 1;
        for (String path : paths) {
            VfsNode node = sys.resolve(path);
            if (node == null) {
                sb.append("ls: cannot access '").append(path)
                        .append("': No such file or directory\n");
                continue;
            }
            if (multiple) {
                sb.append(path).append(":\n");
            }
            if (!node.isDirectory()) {
                sb.append(renderEntry(node, longFmt)).append('\n');
                continue;
            }
            List<VfsNode> children = new ArrayList<>(node.getChildren().values());
            if (longFmt) {
                sb.append("total ").append(children.size()).append('\n');
            }
            for (VfsNode child : children) {
                if (!all && child.getName().startsWith(".")) {
                    continue;
                }
                sb.append(renderEntry(child, longFmt)).append('\n');
            }
        }
        return CommandResult.ok(sb.toString());
    }

    private String renderEntry(VfsNode node, boolean longFmt) {
        if (!longFmt) {
            return node.getName();
        }
        return String.format("%s %d %s %s %8d %s %s",
                node.permissionString(), node.isDirectory() ? 2 : 1,
                node.getOwner(), node.getGroup(),
                node.isDirectory() ? 4096 : node.getContent().length(),
                LS_DATE.format(node.getModifiedAt()), node.getName());
    }

    private CommandResult cd(String[] args, SimulatedSystem sys) {
        String target;
        if (args.length == 0) {
            target = SimulatedSystem.HOME;
        } else if ("-".equals(args[0])) {
            target = sys.getPreviousCwd();
        } else {
            target = args[0];
        }
        VfsNode node = sys.resolve(target);
        if (node == null) {
            return CommandResult.error("bash: cd: " + target + ": No such file or directory");
        }
        if (!node.isDirectory()) {
            return CommandResult.error("bash: cd: " + target + ": Not a directory");
        }
        sys.setCwd(sys.absolute(target));
        return CommandResult.ok("");
    }

    private CommandResult mkdir(String[] args, SimulatedSystem sys) {
        if (args.length == 0) {
            return CommandResult.error("mkdir: missing operand");
        }
        StringBuilder sb = new StringBuilder();
        for (String arg : args) {
            String abs = sys.absolute(arg);
            String parentPath = parent(abs);
            VfsNode parentNode = sys.resolve(parentPath);
            if (parentNode == null || !parentNode.isDirectory()) {
                sb.append("mkdir: cannot create directory '").append(arg)
                        .append("': No such file or directory\n");
                continue;
            }
            String name = basename(abs);
            if (parentNode.getChild(name) != null) {
                sb.append("mkdir: cannot create directory '").append(arg)
                        .append("': File exists\n");
                continue;
            }
            parentNode.addChild(VfsNode.dir(name, 0755));
        }
        return sb.length() == 0 ? CommandResult.ok("") : CommandResult.error(sb.toString());
    }

    private CommandResult rmdir(String[] args, SimulatedSystem sys) {
        if (args.length == 0) {
            return CommandResult.error("rmdir: missing operand");
        }
        StringBuilder sb = new StringBuilder();
        for (String arg : args) {
            VfsNode node = sys.resolve(arg);
            if (node == null) {
                sb.append("rmdir: failed to remove '").append(arg)
                        .append("': No such file or directory\n");
            } else if (!node.isDirectory()) {
                sb.append("rmdir: failed to remove '").append(arg)
                        .append("': Not a directory\n");
            } else if (!node.getChildren().isEmpty()) {
                sb.append("rmdir: failed to remove '").append(arg)
                        .append("': Directory not empty\n");
            } else {
                removeFromParent(sys, arg, node);
            }
        }
        return sb.length() == 0 ? CommandResult.ok("") : CommandResult.error(sb.toString());
    }

    private CommandResult touch(String[] args, SimulatedSystem sys) {
        if (args.length == 0) {
            return CommandResult.error("touch: missing file operand");
        }
        for (String arg : args) {
            VfsNode node = sys.resolve(arg);
            if (node == null) {
                String abs = sys.absolute(arg);
                VfsNode parentNode = sys.resolve(parent(abs));
                if (parentNode == null || !parentNode.isDirectory()) {
                    return CommandResult.error("touch: cannot touch '" + arg
                            + "': No such file or directory");
                }
                parentNode.addChild(VfsNode.file(basename(abs), "", 0644));
            } else if (!node.isDirectory()) {
                node.touch();
            }
        }
        return CommandResult.ok("");
    }

    private CommandResult rm(String[] args, SimulatedSystem sys) {
        boolean recursive = false;
        boolean force = false;
        List<String> targets = new ArrayList<>();
        for (String arg : args) {
            if (arg.startsWith("-")) {
                if (arg.contains("r")) {
                    recursive = true;
                }
                if (arg.contains("f")) {
                    force = true;
                }
            } else {
                targets.add(arg);
            }
        }
        StringBuilder sb = new StringBuilder();
        for (String target : targets) {
            VfsNode node = sys.resolve(target);
            if (node == null) {
                if (!force) {
                    sb.append("rm: cannot remove '").append(target)
                            .append("': No such file or directory\n");
                }
            } else if (node.isDirectory() && !recursive) {
                sb.append("rm: cannot remove '").append(target).append("': Is a directory\n");
            } else {
                removeFromParent(sys, target, node);
            }
        }
        return sb.length() == 0 ? CommandResult.ok("") : CommandResult.error(sb.toString());
    }

    private CommandResult cat(String[] args, SimulatedSystem sys) {
        if (args.length == 0) {
            return CommandResult.error("cat: missing operand");
        }
        StringBuilder sb = new StringBuilder();
        boolean failed = false;
        for (String arg : args) {
            VfsNode node = sys.resolve(arg);
            if (node == null) {
                sb.append("cat: ").append(arg).append(": No such file or directory\n");
                failed = true;
            } else if (node.isDirectory()) {
                sb.append("cat: ").append(arg).append(": Is a directory\n");
                failed = true;
            } else {
                sb.append(node.getContent());
            }
        }
        return failed ? CommandResult.error(sb.toString()) : CommandResult.ok(sb.toString());
    }

    private CommandResult echo(String[] args, SimulatedSystem sys) {
        int redirect = -1;
        for (int i = 0; i < args.length; i++) {
            if (">".equals(args[i]) || ">>".equals(args[i])) {
                redirect = i;
                break;
            }
        }
        if (redirect < 0) {
            return CommandResult.ok(String.join(" ", args));
        }
        if (redirect + 1 >= args.length) {
            return CommandResult.error("bash: syntax error near unexpected token '" + args[redirect] + "'");
        }
        boolean append = ">>".equals(args[redirect]);
        String text = String.join(" ", slice(args, 0, redirect));
        String filePath = args[redirect + 1];
        VfsNode file = sys.resolve(filePath);
        if (file == null) {
            String abs = sys.absolute(filePath);
            VfsNode parentNode = sys.resolve(parent(abs));
            if (parentNode == null || !parentNode.isDirectory()) {
                return CommandResult.error("bash: " + filePath + ": No such file or directory");
            }
            file = VfsNode.file(basename(abs), "", 0644);
            parentNode.addChild(file);
        }
        if (file.isDirectory()) {
            return CommandResult.error("bash: " + filePath + ": Is a directory");
        }
        String newContent = append ? file.getContent() + text + "\n" : text + "\n";
        file.setContent(newContent);
        return CommandResult.ok("");
    }

    private CommandResult cp(String[] args, SimulatedSystem sys) {
        if (args.length < 2) {
            return CommandResult.error("cp: missing destination file operand");
        }
        String dest = args[args.length - 1];
        List<String> sources = List.of(args).subList(0, args.length - 1);
        StringBuilder sb = new StringBuilder();
        for (String src : sources) {
            VfsNode srcNode = sys.resolve(src);
            if (srcNode == null) {
                sb.append("cp: cannot stat '").append(src).append("': No such file or directory\n");
            } else if (srcNode.isDirectory()) {
                sb.append("cp: -r not specified; omitting directory '").append(src).append("'\n");
            } else {
                VfsNode destNode = sys.resolve(dest);
                String targetName = destNode != null && destNode.isDirectory() ? basename(src) : basename(dest);
                VfsNode targetParent = destNode != null && destNode.isDirectory() ? destNode : sys.resolve(parent(sys.absolute(dest)));
                if (targetParent == null || !targetParent.isDirectory()) {
                    sb.append("cp: cannot create regular file '").append(dest)
                            .append("': No such file or directory\n");
                } else {
                    VfsNode copy = VfsNode.file(targetName, srcNode.getContent(), srcNode.getMode());
                    targetParent.addChild(copy);
                }
            }
        }
        return sb.length() == 0 ? CommandResult.ok("") : CommandResult.error(sb.toString());
    }

    private CommandResult mv(String[] args, SimulatedSystem sys) {
        if (args.length < 2) {
            return CommandResult.error("mv: missing destination file operand");
        }
        String dest = args[args.length - 1];
        List<String> sources = List.of(args).subList(0, args.length - 1);
        StringBuilder sb = new StringBuilder();
        for (String src : sources) {
            VfsNode srcNode = sys.resolve(src);
            if (srcNode == null) {
                sb.append("mv: cannot stat '").append(src).append("': No such file or directory\n");
                continue;
            }
            removeFromParent(sys, src, srcNode);
            VfsNode destNode = sys.resolve(dest);
            String targetName = destNode != null && destNode.isDirectory() ? basename(src) : basename(dest);
            VfsNode targetParent = destNode != null && destNode.isDirectory() ? destNode : sys.resolve(parent(sys.absolute(dest)));
            if (targetParent == null || !targetParent.isDirectory()) {
                sb.append("mv: cannot move '").append(src).append("' to '").append(dest)
                        .append("': No such file or directory\n");
            } else {
                srcNode.rename(targetName);
                targetParent.addChild(srcNode);
            }
        }
        return sb.length() == 0 ? CommandResult.ok("") : CommandResult.error(sb.toString());
    }

    private CommandResult chmod(String[] args, SimulatedSystem sys) {
        if (args.length < 2) {
            return CommandResult.error("chmod: missing operand");
        }
        int mode;
        try {
            mode = Integer.parseInt(args[0], 8);
        } catch (NumberFormatException e) {
            return CommandResult.error("chmod: invalid mode: '" + args[0] + "'");
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < args.length; i++) {
            VfsNode node = sys.resolve(args[i]);
            if (node == null) {
                sb.append("chmod: cannot access '").append(args[i])
                        .append("': No such file or directory\n");
            } else {
                node.setMode(mode);
            }
        }
        return sb.length() == 0 ? CommandResult.ok("") : CommandResult.error(sb.toString());
    }

    // ---------- 系统状态命令 ----------

    private CommandResult ps(String[] args, SimulatedSystem sys) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-8s %6s %5s %5s   %s%n", "USER", "PID", "%CPU", "%MEM", "COMMAND"));
        for (SimProcess p : sys.getProcesses()) {
            sb.append(String.format("%-8s %6d %5.1f %5.1f   %s%n",
                    p.user(), p.pid(), p.cpu(), p.mem(), p.command()));
        }
        return CommandResult.ok(sb.toString());
    }

    private CommandResult top(String[] args, SimulatedSystem sys) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("top - %s  load average: %s%n",
                DATE_FMT.format(LocalDateTime.now()), sys.getLoadAverage()));
        sb.append("Tasks: ").append(sys.getProcesses().size())
                .append(" total,   1 running,   ").append(sys.getProcesses().size() - 1)
                .append(" sleeping,   0 stopped,   0 zombie\n");
        double us = sys.getCpuUsage();
        sb.append(String.format("%%Cpu(s): %5.1f us, %5.1f sy,  0.0 ni, %5.1f id,  1.0 wa,  0.2 st%n",
                us, us / 4.0, 100 - us));
        sb.append(String.format("MiB Mem : %8.1f total, %8.1f free, %8.1f used,    0.0 buff/cache%n",
                sys.getMemTotalMb() * 1.0, (sys.getMemTotalMb() - sys.getMemUsedMb()) * 1.0,
                sys.getMemUsedMb() * 1.0));
        sb.append(String.format("MiB Swap: %8.1f total, %8.1f free, %8.1f used%n%n",
                sys.getSwapTotalMb() * 1.0, (sys.getSwapTotalMb() - sys.getSwapUsedMb()) * 1.0,
                sys.getSwapUsedMb() * 1.0));
        sb.append(String.format("    PID %-8s %5s %5s   %s%n", "USER", "%CPU", "%MEM", "COMMAND"));
        List<SimProcess> sorted = new ArrayList<>(sys.getProcesses());
        sorted.sort(Comparator.comparingDouble(SimProcess::cpu).reversed());
        for (SimProcess p : sorted) {
            sb.append(String.format("%7d %-8s %5.1f %5.1f   %s%n",
                    p.pid(), p.user(), p.cpu(), p.mem(), p.command()));
        }
        return CommandResult.ok(sb.toString());
    }

    private CommandResult df(String[] args, SimulatedSystem sys) {
        boolean human = false;
        for (String arg : args) {
            if (arg.contains("h")) {
                human = true;
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-12s %-6s %8s %8s %8s %5s %s%n",
                "Filesystem", "Type", "Size", "Used", "Avail", "Use%", "Mounted on"));
        for (SimulatedSystem.DiskMount d : sys.getDisks()) {
            long avail = d.totalMb() - d.usedMb();
            int usePct = (int) Math.round(d.usedMb() * 100.0 / d.totalMb());
            if (human) {
                sb.append(String.format("%-12s %-6s %8s %8s %8s %4d%% %s%n",
                        d.filesystem(), d.type(), human(d.totalMb()), human(d.usedMb()),
                        human(avail), usePct, d.mountPoint()));
            } else {
                sb.append(String.format("%-12s %-6s %8d %8d %8d %4d%% %s%n",
                        d.filesystem(), d.type(), d.totalMb() * 1024, d.usedMb() * 1024,
                        avail * 1024, usePct, d.mountPoint()));
            }
        }
        return CommandResult.ok(sb.toString());
    }

    private CommandResult free(String[] args, SimulatedSystem sys) {
        boolean inMb = false;
        for (String arg : args) {
            if (arg.contains("m")) {
                inMb = true;
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-12s %12s %12s %12s%n", "", "total", "used", "free"));
        long freeMem = sys.getMemTotalMb() - sys.getMemUsedMb();
        long freeSwap = sys.getSwapTotalMb() - sys.getSwapUsedMb();
        if (inMb) {
            sb.append(String.format("%-12s %12d %12d %12d%n", "Mem:", sys.getMemTotalMb(),
                    sys.getMemUsedMb(), freeMem));
            sb.append(String.format("%-12s %12d %12d %12d%n", "Swap:", sys.getSwapTotalMb(),
                    sys.getSwapUsedMb(), freeSwap));
        } else {
            sb.append(String.format("%-12s %12d %12d %12d%n", "Mem:", sys.getMemTotalMb() * 1024,
                    sys.getMemUsedMb() * 1024, freeMem * 1024));
            sb.append(String.format("%-12s %12d %12d %12d%n", "Swap:", sys.getSwapTotalMb() * 1024,
                    sys.getSwapUsedMb() * 1024, freeSwap * 1024));
        }
        return CommandResult.ok(sb.toString());
    }

    private CommandResult history(String[] args, SimulatedSystem sys) {
        List<String> h = sys.getHistory();
        StringBuilder sb = new StringBuilder();
        // 最后一条是 history 自身，不显示
        for (int i = 0; i < h.size() - 1; i++) {
            sb.append(String.format("%4d  %s%n", i + 1, h.get(i)));
        }
        return CommandResult.ok(sb.toString());
    }

    // ---------- 服务与日志 ----------

    private CommandResult systemctl(String[] args, SimulatedSystem sys) {
        if (args.length == 0) {
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("%-16s %-10s %s%n", "UNIT", "STATE", "DESCRIPTION"));
            for (Map.Entry<String, Boolean> e : sys.getServices().entrySet()) {
                sb.append(String.format("%-16s %-10s %s%n", e.getKey(),
                        e.getValue() ? "active" : "inactive", serviceDesc(e.getKey())));
            }
            return CommandResult.ok(sb.toString());
        }
        String action = args[0];
        if (args.length < 2) {
            return CommandResult.error("systemctl: missing unit argument");
        }
        String unit = args[1];
        if (!sys.getServices().containsKey(unit)) {
            return CommandResult.error("Unit " + unit + ".service could not be found.");
        }
        switch (action) {
            case "status" -> {
                boolean running = sys.getServices().get(unit);
                StringBuilder sb = new StringBuilder();
                sb.append("● ").append(unit).append(".service - ").append(serviceDesc(unit)).append('\n');
                sb.append("   Loaded: loaded (/etc/systemd/system/").append(unit).append(".service; enabled)\n");
                sb.append("   Active: ").append(running ? "active (running)" : "inactive (dead)").append('\n');
                sb.append(running ? "   Main PID: " + (1000 + Math.abs(unit.hashCode() % 400)) + " (" + unit + ")\n" : "");
                return CommandResult.ok(sb.toString());
            }
            case "start" -> {
                sys.getServices().put(unit, true);
                return CommandResult.ok("Started " + unit + ".service.");
            }
            case "stop" -> {
                sys.getServices().put(unit, false);
                return CommandResult.ok("Stopped " + unit + ".service.");
            }
            case "restart" -> {
                sys.getServices().put(unit, true);
                return CommandResult.ok("Restarted " + unit + ".service.");
            }
            default -> {
                return CommandResult.error("Unknown operation " + action + ".");
            }
        }
    }

    private String serviceDesc(String unit) {
        return switch (unit) {
            case "mysql" -> "MySQL 数据库服务";
            case "nginx" -> "Nginx 反向代理";
            case "his-web" -> "HIS 门诊挂号 Web 服务";
            case "emr-service" -> "电子病历服务";
            case "pacs-service" -> "影像归档服务";
            case "lis-service" -> "检验信息服务";
            case "backup-service" -> "数据库备份服务";
            default -> unit;
        };
    }

    private CommandResult journalctl(String[] args, SimulatedSystem sys) {
        String unit = null;
        for (int i = 0; i < args.length; i++) {
            if ("-u".equals(args[i]) && i + 1 < args.length) {
                unit = args[i + 1];
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append("-- Logs begin at Thu 2026-12-01 08:00:00 CST. --\n");
        String[][] logs = {
                {"his-web", "Dec 17 09:02:11 medops-server his-web[1288]: 门诊挂号服务启动完成"},
                {"his-web", "Dec 17 10:15:02 medops-server his-web[1288]: 数据库连接池使用率 78%"},
                {"emr-service", "Dec 17 10:20:11 medops-server emr-service[1301]: 病历归档失败，重试中"},
                {"emr-service", "Dec 17 10:20:12 medops-server emr-service[1301]: 重试成功，病历已归档"},
                {"mysql", "Dec 17 08:55:00 medops-server mysqld[823]: ready for connections"},
                {"mysql", "Dec 17 10:30:00 medops-server mysqld[823]: Aborted connection 12 to db his"},
                {"nginx", "Dec 17 09:01:00 medops-server nginx[1043]: worker process ready"}
        };
        for (String[] log : logs) {
            if (unit == null || unit.equals(log[0])) {
                sb.append(log[1]).append('\n');
            }
        }
        return CommandResult.ok(sb.toString());
    }

    // ---------- 工具方法 ----------

    private List<String> tokenize(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        char quote = 0;
        boolean hasToken = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quote != 0) {
                if (c == quote) {
                    quote = 0;
                } else {
                    current.append(c);
                }
                hasToken = true;
            } else if (c == '\'' || c == '"') {
                quote = c;
                hasToken = true;
            } else if (Character.isWhitespace(c)) {
                if (hasToken) {
                    tokens.add(current.toString());
                    current.setLength(0);
                    hasToken = false;
                }
            } else {
                current.append(c);
                hasToken = true;
            }
        }
        if (hasToken) {
            tokens.add(current.toString());
        }
        return tokens;
    }

    private String parent(String abs) {
        int idx = abs.lastIndexOf('/');
        return idx <= 0 ? "/" : abs.substring(0, idx);
    }

    private String basename(String path) {
        int idx = path.lastIndexOf('/');
        return idx < 0 ? path : path.substring(idx + 1);
    }

    private String[] slice(String[] arr, int from, int to) {
        String[] result = new String[to - from];
        System.arraycopy(arr, from, result, 0, to - from);
        return result;
    }

    private void removeFromParent(SimulatedSystem sys, String target, VfsNode node) {
        String abs = sys.absolute(target);
        VfsNode parentNode = sys.resolve(parent(abs));
        if (parentNode != null && parentNode.isDirectory()) {
            parentNode.getChildren().remove(basename(abs));
        }
    }

    private String human(long mb) {
        if (mb >= 1024) {
            double gb = mb / 1024.0;
            return gb >= 10 ? String.format("%.0fG", gb) : String.format("%.1fG", gb);
        }
        return mb + "M";
    }
}
