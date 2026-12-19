package com.medops.module.lab.sim;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Linux 命令模拟引擎：解析并执行受限模拟命令，绝不调用宿主机 Shell。
 * 所有命令操作统一的 {@link SimulatedSystem} 状态。
 */
public class LinuxCommandEngine {

    @FunctionalInterface
    public interface Handler {
        CommandResult run(String[] args, String stdin, SimulatedSystem sys);
    }

    private final Map<String, Handler> handlers = new LinkedHashMap<>();

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("EEE MMM dd HH:mm:ss yyyy");

    public LinuxCommandEngine() {
        registerFileCommands();
        registerTextCommands();
        registerMore();
    }

    /** 命令错误（转换为 exitCode!=0 的结果）。 */
    private static final class CmdError extends RuntimeException {
        CmdError(String msg) {
            super(msg);
        }
    }

    private void register(String name, Handler h) {
        handlers.put(name, h);
    }

    public List<String> commandNames() {
        return new ArrayList<>(handlers.keySet());
    }

    public CommandResult execute(String line, SimulatedSystem sys) {
        String trimmed = line == null ? "" : line.trim();
        if (trimmed.isEmpty()) {
            return CommandResult.ok("");
        }
        sys.recordHistory(trimmed);
        LinuxCommandParser.ParsedLine parsed = LinuxCommandParser.parse(trimmed);
        StringBuilder result = new StringBuilder();
        String stdin = null;
        int lastExit = 0;
        boolean skip = false;
        for (LinuxCommandParser.Segment seg : parsed.getSegments()) {
            if (skip) {
                // && 短路：整条被跳过的命令（含其管道后续段）都不执行
                if (seg.getNext() != LinuxCommandParser.Chain.PIPE) {
                    skip = seg.getNext() == LinuxCommandParser.Chain.AND;
                }
                continue;
            }
            List<String> argv = seg.getArgv();
            if (argv.isEmpty()) {
                continue;
            }
            CommandResult r = dispatch(argv, stdin, sys);
            lastExit = r.exitCode();
            String out = r.output() == null ? "" : r.output();
            if (seg.getRedirectOp() != null) {
                CommandResult rr = applyRedirect(out, seg, sys);
                if (rr.exitCode() != 0) {
                    return rr;
                }
                out = "";
            }
            boolean piped = seg.getNext() == LinuxCommandParser.Chain.PIPE;
            stdin = piped ? out : null;
            if (!piped) {
                result.append(out);
            }
            skip = seg.getNext() == LinuxCommandParser.Chain.AND && lastExit != 0;
        }
        return new CommandResult(result.toString(), lastExit);
    }

    private CommandResult dispatch(List<String> argv, String stdin, SimulatedSystem sys) {
        String cmd = argv.get(0);
        Handler h = handlers.get(cmd);
        if (h == null) {
            return CommandResult.error("bash: " + cmd + ": command not found");
        }
        String[] args = argv.subList(1, argv.size()).toArray(new String[0]);
        try {
            return h.run(args, stdin, sys);
        } catch (CmdError e) {
            return CommandResult.error(e.getMessage());
        }
    }

    private CommandResult applyRedirect(String out, LinuxCommandParser.Segment seg, SimulatedSystem sys) {
        String target = seg.getRedirectTarget();
        if (target == null) {
            return CommandResult.error("bash: syntax error near unexpected token '" + seg.getRedirectOp() + "'");
        }
        if ("/dev/null".equals(target)) {
            return CommandResult.ok("");
        }
        VfsNode file = sys.resolve(target);
        if (file == null) {
            VfsNode parent = sys.resolve(sys.parent(target));
            if (parent == null || !parent.isDirectory()) {
                return CommandResult.error("bash: " + target + ": No such file or directory");
            }
            if (!sys.canWrite(parent)) {
                return CommandResult.error("bash: " + target + ": Permission denied");
            }
            file = VfsNode.file(sys.basename(target), "", sys.currentUser(), "root", 0644);
            parent.addChild(file);
        }
        if (file.isDirectory()) {
            return CommandResult.error("bash: " + target + ": Is a directory");
        }
        if (!sys.canWrite(file)) {
            return CommandResult.error("bash: " + target + ": Permission denied");
        }
        String existing = file.getContent() == null ? "" : file.getContent();
        file.setContent(">>".equals(seg.getRedirectOp()) ? existing + out : out);
        return CommandResult.ok("");
    }

    // ---------------- 通用辅助 ----------------

    /** ls -l 的单行输出。 */
    private static String longLine(VfsNode n, String name) {
        return n.permissionString() + " 1 " + n.getOwner() + ' ' + n.getGroup()
                + String.format(" %6d Dec 17 09:00 ", n.size()) + name + '\n';
    }

    private static final java.util.regex.Pattern IPV4 =
            java.util.regex.Pattern.compile("\\d{1,3}(\\.\\d{1,3}){3}");

    /** 解析命令参数里的目标主机：DNS/主机表优先，字面 IP 原样返回，未知主机返回 null。 */
    private static String resolveTarget(SimulatedSystem sys, String host) {
        String ip = sys.resolveHost(host);
        if (ip == null && IPV4.matcher(host).matches()) {
            return host;
        }
        return ip;
    }

    /** 占用端口的进程是否就是同一个应用（按 jar 名或应用名逐词比较）。 */
    private static boolean isSameApp(String ownerCommand, String jarFile) {
        String base = jarFile.substring(jarFile.lastIndexOf('/') + 1);
        String appName = base.endsWith(".jar") ? base.substring(0, base.length() - 4) : base;
        for (String token : ownerCommand.split("\\s+")) {
            String t = token.substring(token.lastIndexOf('/') + 1);
            if (t.equals(base) || t.equals(appName) || t.equals(appName + ".jar")) {
                return true;
            }
        }
        return false;
    }

    /** JAR 的监听端口：优先取同目录 application.yml 的 server.port，默认 8080。 */
    private static int jarPort(SimulatedSystem sys, String jarPath) {
        VfsNode dir = sys.resolve(sys.parent(jarPath));
        VfsNode config = dir == null ? null : dir.child("application.yml");
        if (config != null && config.getContent() != null) {
            for (String line : config.getContent().split("\n")) {
                String t = line.trim();
                if (t.startsWith("port:")) {
                    try {
                        return Integer.parseInt(t.substring("port:".length()).trim());
                    } catch (NumberFormatException ignored) {
                        // 配置异常时回退默认端口
                    }
                }
            }
        }
        return 8080;
    }

    /** 监听端口对应的进程（ss -p / netstat -p 列），无进程归属时返回空串。 */
    private static String portOwner(SimulatedSystem sys, int port) {
        SimProcess p = sys.getProcesses().findByPort(port);
        if (p == null) {
            return "";
        }
        String name = p.command().split("\\s+")[0];
        int slash = name.lastIndexOf('/');
        return "users:((\"" + (slash >= 0 ? name.substring(slash + 1) : name) + "\",pid=" + p.pid() + "))";
    }

    /** 展开路径中的通配符（* 与 ?）；无通配符时原样返回。 */
    private static List<String> expandPaths(SimulatedSystem sys, String raw) {
        List<String> result = new ArrayList<>();
        if (raw == null || raw.isEmpty()) {
            return result;
        }
        if (raw.indexOf('*') < 0 && raw.indexOf('?') < 0) {
            result.add(raw);
            return result;
        }
        String dirPart = raw.contains("/") ? raw.substring(0, raw.lastIndexOf('/')) : ".";
        String pattern = raw.substring(raw.lastIndexOf('/') + 1);
        if (pattern.isEmpty()) {
            result.add(raw);
            return result;
        }
        VfsNode dir = sys.resolve(dirPart.isEmpty() ? "/" : dirPart);
        if (dir == null || !dir.isDirectory()) {
            result.add(raw);
            return result;
        }
        List<String> matched = new ArrayList<>();
        for (String name : dir.getChildren().keySet()) {
            if (!name.startsWith(".") && globMatch(pattern, name)) {
                matched.add(sys.joinPath(sys.absolute(dirPart.isEmpty() ? "/" : dirPart), name));
            }
        }
        matched.sort(String::compareTo);
        if (matched.isEmpty()) {
            result.add(raw);
            return result;
        }
        result.addAll(matched);
        return result;
    }

    private static List<String> linesOf(String s) {
        if (s == null || s.isEmpty()) {
            return new ArrayList<>();
        }
        List<String> list = new ArrayList<>(Arrays.asList(s.split("\n", -1)));
        if (!list.isEmpty() && list.get(list.size() - 1).isEmpty()) {
            list.remove(list.size() - 1);
        }
        return list;
    }

    private static String joinLines(List<String> lines) {
        if (lines.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String l : lines) {
            sb.append(l).append('\n');
        }
        return sb.toString();
    }

    private static List<String> readInput(SimulatedSystem sys, String[] fileArgs, String stdin) {
        List<String> lines = new ArrayList<>();
        if (fileArgs.length == 0) {
            if (stdin == null) {
                return new ArrayList<>();
            }
            return linesOf(stdin);
        }
        for (String f : fileArgs) {
            if ("-".equals(f)) {
                if (stdin != null) {
                    lines.addAll(linesOf(stdin));
                }
                continue;
            }
            VfsNode n = sys.resolve(f);
            if (n == null) {
                throw new CmdError("No such file: " + f);
            }
            if (n.isDirectory()) {
                throw new CmdError("Is a directory: " + f);
            }
            if (!sys.canRead(n)) {
                throw new CmdError("Permission denied: " + f);
            }
            lines.addAll(linesOf(n.getContent()));
        }
        return lines;
    }

    private static String humanBytes(long bytes) {
        if (bytes < 1024) {
            return bytes + "B";
        }
        double k = bytes / 1024.0;
        if (k < 1024) {
            return String.format("%.1fK", k);
        }
        double m = k / 1024.0;
        if (m < 1024) {
            return String.format("%.1fM", m);
        }
        return String.format("%.1fG", m / 1024.0);
    }

    private static String humanMb(long mb) {
        if (mb < 1024) {
            return mb + "M";
        }
        return String.format("%.1fG", mb / 1024.0);
    }

    // ---------------- 文件与目录命令 ----------------

    private void registerFileCommands() {
        register("pwd", (a, stdin, sys) -> CommandResult.ok(sys.getCwd()));

        register("ls", (a, stdin, sys) -> {
            boolean longFmt = false;
            boolean all = false;
            List<String> paths = new ArrayList<>();
            for (String x : a) {
                if (x.startsWith("-") && x.length() > 1) {
                    if (x.contains("l")) longFmt = true;
                    if (x.contains("a")) all = true;
                } else {
                    paths.add(x);
                }
            }
            if (paths.isEmpty()) {
                paths.add(".");
            }
            StringBuilder sb = new StringBuilder();
            for (String raw : paths) {
                for (String path : expandPaths(sys, raw)) {
                    VfsNode dir = sys.resolve(path);
                    if (dir == null) {
                        throw new CmdError("ls: cannot access '" + path + "': No such file or directory");
                    }
                    if (!dir.isDirectory()) {
                        String name = sys.basename(sys.absolute(path));
                        sb.append(longFmt ? longLine(dir, name) : name + "  ");
                        continue;
                    }
                    List<String> names = new ArrayList<>(dir.getChildren().keySet());
                    if (!all) {
                        names.removeIf(n -> n.startsWith("."));
                    }
                    names.sort(String::compareTo);
                    for (String name : names) {
                        VfsNode c = dir.child(name);
                        sb.append(longFmt ? longLine(c, name) : name + "  ");
                    }
                }
            }
            return CommandResult.ok(sb.toString());
        });

        // ll = ls -l（常见别名）
        register("ll", (a, stdin, sys) -> {
            String[] merged = new String[a.length + 1];
            merged[0] = "-l";
            System.arraycopy(a, 0, merged, 1, a.length);
            return handlers.get("ls").run(merged, stdin, sys);
        });

        register("cd", (a, stdin, sys) -> {
            String target;
            if (a.length == 0) {
                VirtualUser u = sys.getUsers().current();
                target = u == null ? "/home/" + sys.currentUser() : u.home();
            } else {
                target = a[0];
            }
            VfsNode n = sys.resolve(target);
            if (n == null) {
                throw new CmdError("cd: " + target + ": No such file or directory");
            }
            if (!n.isDirectory()) {
                throw new CmdError("cd: " + target + ": Not a directory");
            }
            if (!sys.canExecute(n)) {
                throw new CmdError("cd: " + target + ": Permission denied");
            }
            sys.setCwd(sys.absolute(target));
            return CommandResult.ok("");
        });

        register("mkdir", (a, stdin, sys) -> {
            boolean p = false;
            List<String> names = new ArrayList<>();
            for (String x : a) {
                if ("-p".equals(x)) {
                    p = true;
                } else {
                    names.add(x);
                }
            }
            if (names.isEmpty()) {
                throw new CmdError("mkdir: missing operand");
            }
            for (String name : names) {
                VfsNode parent = sys.resolve(sys.parent(name));
                if (parent == null || !parent.isDirectory()) {
                    if (p) {
                        continue;
                    }
                    throw new CmdError("mkdir: cannot create directory '" + name + "': No such file or directory");
                }
                if (!sys.canWrite(parent)) {
                    throw new CmdError("mkdir: cannot create directory '" + name + "': Permission denied");
                }
                String base = sys.basename(name);
                if (parent.child(base) != null) {
                    throw new CmdError("mkdir: cannot create directory '" + name + "': File exists");
                }
                parent.addChild(VfsNode.dir(base, sys.currentUser(), "root", 0755));
            }
            return CommandResult.ok("");
        });

        register("rmdir", (a, stdin, sys) -> {
            if (a.length == 0) {
                throw new CmdError("rmdir: missing operand");
            }
            VfsNode n = sys.resolve(a[0]);
            if (n == null) {
                throw new CmdError("rmdir: failed to remove '" + a[0] + "': No such file or directory");
            }
            if (!n.isDirectory()) {
                throw new CmdError("rmdir: failed to remove '" + a[0] + "': Not a directory");
            }
            if (!n.getChildren().isEmpty()) {
                throw new CmdError("rmdir: failed to remove '" + a[0] + "': Directory not empty");
            }
            VfsNode parent = sys.resolve(sys.parent(a[0]));
            if (parent == null || !sys.canWrite(parent)) {
                throw new CmdError("rmdir: failed to remove '" + a[0] + "': Permission denied");
            }
            parent.removeChild(n.getName());
            return CommandResult.ok("");
        });

        register("touch", (a, stdin, sys) -> {
            if (a.length == 0) {
                throw new CmdError("touch: missing file operand");
            }
            for (String f : a) {
                VfsNode n = sys.resolve(f);
                if (n != null) {
                    n.setModifiedAt(LocalDateTime.now());
                    continue;
                }
                VfsNode parent = sys.resolve(sys.parent(f));
                if (parent == null || !parent.isDirectory()) {
                    throw new CmdError("touch: cannot touch '" + f + "': No such file or directory");
                }
                if (!sys.canWrite(parent)) {
                    throw new CmdError("touch: cannot touch '" + f + "': Permission denied");
                }
                parent.addChild(VfsNode.file(sys.basename(f), "", sys.currentUser(), "root", 0644));
            }
            return CommandResult.ok("");
        });

        register("rm", (a, stdin, sys) -> {
            boolean recursive = false;
            boolean force = false;
            List<String> names = new ArrayList<>();
            for (String x : a) {
                if ("-r".equals(x) || "-rf".equals(x) || "-fr".equals(x)) {
                    recursive = true;
                    force = true;
                } else if ("-f".equals(x)) {
                    force = true;
                } else {
                    names.add(x);
                }
            }
            if (names.isEmpty()) {
                throw new CmdError("rm: missing operand");
            }
            for (String name : names) {
                VfsNode n = sys.resolve(name);
                if (n == null) {
                    if (force) {
                        continue;
                    }
                    throw new CmdError("rm: cannot remove '" + name + "': No such file or directory");
                }
                VfsNode parent = sys.resolve(sys.parent(name));
                if (parent == null || !sys.canWrite(parent)) {
                    throw new CmdError("rm: cannot remove '" + name + "': Permission denied");
                }
                if (n.isDirectory() && !recursive) {
                    throw new CmdError("rm: cannot remove '" + name + "': Is a directory");
                }
                parent.removeChild(n.getName());
            }
            return CommandResult.ok("");
        });

        register("cat", (a, stdin, sys) -> {
            if (a.length == 0) {
                if (stdin == null) {
                    throw new CmdError("cat: missing operand");
                }
                return CommandResult.ok(stdin);
            }
            StringBuilder sb = new StringBuilder();
            boolean failed = false;
            for (String f : a) {
                VfsNode n = sys.resolve(f);
                if (n == null) {
                    sb.append("cat: ").append(f).append(": No such file or directory\n");
                    failed = true;
                } else if (n.isDirectory()) {
                    sb.append("cat: ").append(f).append(": Is a directory\n");
                    failed = true;
                } else if (!sys.canRead(n)) {
                    sb.append("cat: ").append(f).append(": Permission denied\n");
                    failed = true;
                } else {
                    sb.append(n.getContent());
                }
            }
            return failed ? CommandResult.error(sb.toString()) : CommandResult.ok(sb.toString());
        });

        register("cp", (a, stdin, sys) -> {
            boolean recursive = false;
            List<String> rest = new ArrayList<>();
            for (String x : a) {
                if ("-r".equals(x) || "-R".equals(x)) {
                    recursive = true;
                } else {
                    rest.add(x);
                }
            }
            if (rest.size() < 2) {
                throw new CmdError("cp: missing destination file operand");
            }
            String dest = rest.get(rest.size() - 1);
            VfsNode destNode = sys.resolve(dest);
            List<String> sources = rest.subList(0, rest.size() - 1);
            for (String src : sources) {
                VfsNode srcNode = sys.resolve(src);
                if (srcNode == null) {
                    throw new CmdError("cp: cannot stat '" + src + "': No such file or directory");
                }
                if (srcNode.isDirectory() && !recursive) {
                    throw new CmdError("cp: -r not specified; omitting directory '" + src + "'");
                }
                VfsNode targetParent;
                String targetName;
                if (destNode != null && destNode.isDirectory()) {
                    targetParent = destNode;
                    targetName = srcNode.getName();
                } else {
                    targetParent = sys.resolve(sys.parent(dest));
                    targetName = sys.basename(dest);
                }
                if (targetParent == null || !targetParent.isDirectory()) {
                    throw new CmdError("cp: cannot create '" + dest + "': No such file or directory");
                }
                if (!sys.canWrite(targetParent)) {
                    throw new CmdError("cp: cannot create '" + dest + "': Permission denied");
                }
                targetParent.addChild(copyNode(srcNode, targetName));
            }
            return CommandResult.ok("");
        });

        register("mv", (a, stdin, sys) -> {
            if (a.length < 2) {
                throw new CmdError("mv: missing destination file operand");
            }
            String src = a[0];
            String dest = a[1];
            VfsNode srcNode = sys.resolve(src);
            if (srcNode == null) {
                throw new CmdError("mv: cannot stat '" + src + "': No such file or directory");
            }
            VfsNode srcParent = sys.resolve(sys.parent(src));
            VfsNode destNode = sys.resolve(dest);
            String targetParentPath;
            String targetName;
            if (destNode != null && destNode.isDirectory()) {
                targetParentPath = sys.absolute(dest);
                targetName = srcNode.getName();
            } else {
                targetParentPath = sys.parent(dest);
                targetName = sys.basename(dest);
            }
            VfsNode targetParent = sys.resolve(targetParentPath);
            if (targetParent == null || !targetParent.isDirectory()) {
                throw new CmdError("mv: cannot move '" + src + "' to '" + dest + "': No such file or directory");
            }
            if (srcParent == null || !sys.canWrite(srcParent) || !sys.canWrite(targetParent)) {
                throw new CmdError("mv: cannot move '" + src + "': Permission denied");
            }
            srcParent.removeChild(srcNode.getName());
            srcNode.setName(targetName);
            targetParent.addChild(srcNode);
            return CommandResult.ok("");
        });

        register("find", (a, stdin, sys) -> {
            String start = ".";
            String namePattern = null;
            for (int i = 0; i < a.length; i++) {
                if ("-name".equals(a[i]) && i + 1 < a.length) {
                    namePattern = a[i + 1];
                    i++;
                } else if (!a[i].startsWith("-")) {
                    start = a[i];
                }
            }
            VfsNode startNode = sys.resolve(start);
            if (startNode == null) {
                throw new CmdError("find: '" + start + "': No such file or directory");
            }
            String startPath = sys.absolute(start);
            List<String> results = new ArrayList<>();
            collectFind(startNode, startPath, namePattern, results);
            return CommandResult.ok(joinLines(results));
        });

        register("tree", (a, stdin, sys) -> {
            VfsNode start = a.length > 0 ? sys.resolve(a[0]) : sys.resolve(".");
            if (start == null) {
                throw new CmdError("tree: No such file or directory");
            }
            StringBuilder sb = new StringBuilder();
            sb.append(start.getName()).append('\n');
            collectTree(start, "", sb);
            return CommandResult.ok(sb.toString());
        });

        register("stat", (a, stdin, sys) -> {
            if (a.length == 0) {
                throw new CmdError("stat: missing operand");
            }
            VfsNode n = sys.resolve(a[0]);
            if (n == null) {
                throw new CmdError("stat: cannot statx '" + a[0] + "': No such file or directory");
            }
            StringBuilder sb = new StringBuilder();
            sb.append("  File: ").append(n.getName()).append('\n');
            sb.append("  Size: ").append(n.size()).append("\tBlocks: 8\tIO Block: 4096\t").append(n.isDirectory() ? "directory" : "regular file").append('\n');
            sb.append("Device: 0,1\tInode: 1000\tLinks: 1\n");
            sb.append("Access: (").append(n.modeOctal()).append('/').append(n.permissionString()).append(")  Uid: (").append(n.getOwner()).append(")  Gid: (").append(n.getGroup()).append(")\n");
            sb.append("Modify: ").append(n.getModifiedAt() == null ? "-" : n.getModifiedAt().toString()).append('\n');
            return CommandResult.ok(sb.toString());
        });

        register("file", (a, stdin, sys) -> {
            if (a.length == 0) {
                throw new CmdError("file: missing operand");
            }
            StringBuilder sb = new StringBuilder();
            for (String f : a) {
                VfsNode n = sys.resolve(f);
                if (n == null) {
                    sb.append(f).append(": cannot open (No such file or directory)\n");
                    continue;
                }
                sb.append(f).append(": ").append(fileType(n)).append('\n');
            }
            return CommandResult.ok(sb.toString());
        });

        register("du", (a, stdin, sys) -> {
            boolean human = false;
            boolean summary = false;
            List<String> paths = new ArrayList<>();
            for (String x : a) {
                if (x.startsWith("-") && x.length() > 1) {
                    if (x.contains("h")) human = true;
                    if (x.contains("s")) summary = true;
                } else {
                    paths.add(x);
                }
            }
            if (paths.isEmpty()) {
                paths.add(".");
            }
            StringBuilder sb = new StringBuilder();
            for (String raw : paths) {
                for (String path : expandPaths(sys, raw)) {
                    VfsNode n = sys.resolve(path);
                    if (n == null) {
                        throw new CmdError("du: cannot access '" + path + "': No such file or directory");
                    }
                    long bytes = nodeSize(n);
                    String out = human ? humanBytes(bytes) : String.valueOf((bytes + 1023) / 1024);
                    if (summary || !n.isDirectory()) {
                        sb.append(out).append("\t").append(path).append('\n');
                        continue;
                    }
                    sb.append(out).append("\t").append(path).append('\n');
                    for (VfsNode c : n.getChildren().values()) {
                        long cb = nodeSize(c);
                        sb.append(human ? humanBytes(cb) : String.valueOf((cb + 1023) / 1024))
                                .append("\t").append(sys.joinPath(path, c.getName())).append('\n');
                    }
                }
            }
            return CommandResult.ok(sb.toString());
        });

        register("df", (a, stdin, sys) -> {
            boolean human = false;
            for (String x : a) {
                if ("-h".equals(x)) {
                    human = true;
                }
            }
            long total = sys.diskTotalMb();
            long used = sys.diskUsedMb();
            long avail = Math.max(0, total - used);
            int pct = total == 0 ? 0 : (int) Math.round(used * 100.0 / total);
            String header = "Filesystem      Size  Used Avail Use% Mounted on\n";
            String rootLine = String.format("/dev/sda1 %8s %5s %5s %3d%% /\n",
                    human ? humanMb(total) : String.valueOf(total),
                    human ? humanMb(used) : String.valueOf(used),
                    human ? humanMb(avail) : String.valueOf(avail), pct);
            String tmpLine = human ? "tmpfs          1.6G   10M  1.6G   1% /dev/shm\n" : "tmpfs          1600   10  1590   1% /dev/shm\n";
            return CommandResult.ok(header + rootLine + tmpLine);
        });
    }

    private static VfsNode copyNode(VfsNode src, String newName) {
        VfsNode copy;
        if (src.isDirectory()) {
            copy = VfsNode.dir(newName, src.getOwner(), src.getGroup(), src.getMode());
            for (VfsNode c : src.getChildren().values()) {
                copy.addChild(copyNode(c, c.getName()));
            }
        } else {
            copy = VfsNode.file(newName, src.getContent(), src.getOwner(), src.getGroup(), src.getMode());
        }
        return copy;
    }

    private static long nodeSize(VfsNode n) {
        long total = n.size();
        if (n.isDirectory()) {
            for (VfsNode c : n.getChildren().values()) {
                total += nodeSize(c);
            }
        }
        return total;
    }

    private static void collectFind(VfsNode node, String path, String pattern, List<String> results) {
        if (pattern == null || globMatch(pattern, node.getName())) {
            results.add(path);
        }
        if (node.isDirectory()) {
            for (VfsNode c : node.getChildren().values()) {
                collectFind(c, "/".equals(path) ? "/" + c.getName() : path + "/" + c.getName(), pattern, results);
            }
        }
    }

    private static void collectTree(VfsNode node, String indent, StringBuilder sb) {
        List<VfsNode> children = new ArrayList<>(node.getChildren().values());
        for (int i = 0; i < children.size(); i++) {
            VfsNode c = children.get(i);
            boolean last = i == children.size() - 1;
            sb.append(indent).append(last ? "└── " : "├── ").append(c.getName()).append('\n');
            if (c.isDirectory()) {
                collectTree(c, indent + (last ? "    " : "│   "), sb);
            }
        }
    }

    private static boolean globMatch(String pattern, String name) {
        String regex = pattern.replace(".", "\\.").replace("*", ".*").replace("?", ".");
        return name.matches(regex);
    }

    private static String fileType(VfsNode n) {
        if (n.isDirectory()) {
            return "directory";
        }
        String c = n.getContent();
        if (c == null || c.isEmpty()) {
            return "empty";
        }
        if (c.startsWith("<binary>")) {
            return "ELF 64-bit LSB executable, x86-64";
        }
        if (c.contains("\u0000")) {
            return "data";
        }
        return "ASCII text";
    }

    // ---------------- 文本处理命令 ----------------

    private void registerTextCommands() {
        register("echo", (a, stdin, sys) -> CommandResult.ok(String.join(" ", a)));

        register("grep", (a, stdin, sys) -> {
            boolean ignoreCase = false;
            boolean invert = false;
            String pattern = null;
            List<String> files = new ArrayList<>();
            for (String x : a) {
                if ("-i".equals(x)) {
                    ignoreCase = true;
                } else if ("-v".equals(x)) {
                    invert = true;
                } else if (pattern == null) {
                    pattern = x;
                } else {
                    files.add(x);
                }
            }
            if (pattern == null) {
                throw new CmdError("grep: missing pattern");
            }
            List<String> lines = readInput(sys, files.toArray(new String[0]), stdin);
            String pat = ignoreCase ? pattern.toLowerCase() : pattern;
            StringBuilder sb = new StringBuilder();
            boolean any = false;
            for (String l : lines) {
                boolean match = ignoreCase ? l.toLowerCase().contains(pat) : l.contains(pat);
                if (invert) {
                    match = !match;
                }
                if (match) {
                    sb.append(l).append('\n');
                    any = true;
                }
            }
            return any ? CommandResult.ok(sb.toString()) : CommandResult.error("");
        });

        register("head", (a, stdin, sys) -> {
            int n = 10;
            List<String> files = new ArrayList<>();
            for (int i = 0; i < a.length; i++) {
                if ("-n".equals(a[i]) && i + 1 < a.length) {
                    n = Integer.parseInt(a[i + 1]);
                    i++;
                } else if (a[i].startsWith("-n")) {
                    n = Integer.parseInt(a[i].substring(2));
                } else {
                    files.add(a[i]);
                }
            }
            List<String> lines = readInput(sys, files.toArray(new String[0]), stdin);
            return CommandResult.ok(joinLines(lines.subList(0, Math.min(n, lines.size()))));
        });

        register("tail", (a, stdin, sys) -> {
            int n = 10;
            List<String> files = new ArrayList<>();
            for (int i = 0; i < a.length; i++) {
                if ("-n".equals(a[i]) && i + 1 < a.length) {
                    n = Integer.parseInt(a[i + 1]);
                    i++;
                } else if (a[i].startsWith("-n")) {
                    n = Integer.parseInt(a[i].substring(2));
                } else {
                    files.add(a[i]);
                }
            }
            List<String> lines = readInput(sys, files.toArray(new String[0]), stdin);
            int from = Math.max(0, lines.size() - n);
            return CommandResult.ok(joinLines(lines.subList(from, lines.size())));
        });

        register("wc", (a, stdin, sys) -> {
            boolean linesOnly = false;
            boolean wordsOnly = false;
            List<String> files = new ArrayList<>();
            for (String x : a) {
                if ("-l".equals(x)) {
                    linesOnly = true;
                } else if ("-w".equals(x)) {
                    wordsOnly = true;
                } else if (!x.startsWith("-")) {
                    files.add(x);
                }
            }
            List<String> lines = readInput(sys, files.toArray(new String[0]), stdin);
            int lc = lines.size();
            int wc = 0;
            int cc = 0;
            for (String l : lines) {
                wc += l.trim().isEmpty() ? 0 : l.trim().split("\\s+").length;
                cc += l.length() + 1;
            }
            if (linesOnly) {
                return CommandResult.ok(lc + "\n");
            }
            if (wordsOnly) {
                return CommandResult.ok(wc + "\n");
            }
            return CommandResult.ok(String.format("%4d %4d %4d\n", lc, wc, cc));
        });

        register("sort", (a, stdin, sys) -> {
            boolean reverse = false;
            List<String> files = new ArrayList<>();
            for (String x : a) {
                if ("-r".equals(x)) {
                    reverse = true;
                } else if (!x.startsWith("-")) {
                    files.add(x);
                }
            }
            List<String> lines = readInput(sys, files.toArray(new String[0]), stdin);
            lines.sort(String::compareTo);
            if (reverse) {
                java.util.Collections.reverse(lines);
            }
            return CommandResult.ok(joinLines(lines));
        });

        register("uniq", (a, stdin, sys) -> {
            boolean count = false;
            List<String> files = new ArrayList<>();
            for (String x : a) {
                if ("-c".equals(x)) {
                    count = true;
                } else if (!x.startsWith("-")) {
                    files.add(x);
                }
            }
            List<String> lines = readInput(sys, files.toArray(new String[0]), stdin);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < lines.size(); i++) {
                int j = i + 1;
                while (j < lines.size() && lines.get(j).equals(lines.get(i))) {
                    j++;
                }
                if (count) {
                    sb.append(String.format("%7d %s%n", j - i, lines.get(i)));
                } else {
                    sb.append(lines.get(i)).append('\n');
                }
                i = j - 1;
            }
            return CommandResult.ok(sb.toString());
        });

        register("cut", (a, stdin, sys) -> {
            String delim = "\t";
            int field = 1;
            List<String> files = new ArrayList<>();
            for (int i = 0; i < a.length; i++) {
                String x = a[i];
                if ("-d".equals(x) && i + 1 < a.length) {
                    delim = a[++i];
                } else if (x.startsWith("-d") && x.length() > 2) {
                    delim = x.substring(2);
                } else if ("-f".equals(x) && i + 1 < a.length) {
                    field = Integer.parseInt(a[++i]);
                } else if (x.startsWith("-f") && x.length() > 2) {
                    field = Integer.parseInt(x.substring(2));
                } else if (!x.startsWith("-")) {
                    files.add(x);
                }
            }
            List<String> lines = readInput(sys, files.toArray(new String[0]), stdin);
            StringBuilder sb = new StringBuilder();
            for (String l : lines) {
                String[] parts = l.split(java.util.regex.Pattern.quote(delim), -1);
                sb.append(field >= 1 && field <= parts.length ? parts[field - 1] : "").append('\n');
            }
            return CommandResult.ok(sb.toString());
        });

        register("tee", (a, stdin, sys) -> {
            if (a.length == 0) {
                throw new CmdError("tee: missing file operand");
            }
            String content = stdin == null ? "" : stdin;
            String target = a[a.length - 1];
            VfsNode file = sys.resolve(target);
            if (file == null) {
                VfsNode parent = sys.resolve(sys.parent(target));
                if (parent == null || !parent.isDirectory()) {
                    throw new CmdError("tee: " + target + ": No such file or directory");
                }
                file = VfsNode.file(sys.basename(target), "", sys.currentUser(), "root", 0644);
                parent.addChild(file);
            }
            file.setContent("--append".equals(a[0]) && file.getContent() != null ? file.getContent() + content : content);
            return CommandResult.ok(content);
        });

        register("less", (a, stdin, sys) -> {
            if (a.length == 0) {
                return CommandResult.ok(stdin == null ? "" : stdin);
            }
            VfsNode n = sys.resolve(a[0]);
            if (n == null) {
                throw new CmdError("less: " + a[0] + ": No such file or directory");
            }
            if (n.isDirectory()) {
                throw new CmdError("less: " + a[0] + ": Is a directory");
            }
            return CommandResult.ok(n.getContent() + "(END)");
        });
    }

    private void registerMore() {
        registerUserCommands();
        registerSystemCommands();
        registerServiceCommands();
        registerNetworkCommands();
        registerDatabaseCommands();
        registerDockerCommands();
        registerJavaCommands();
        registerTerminalCommands();
    }

    // ---------------- 用户与权限命令 ----------------

    private void registerUserCommands() {
        register("whoami", (a, stdin, sys) -> CommandResult.ok(sys.currentUser()));

        register("id", (a, stdin, sys) -> {
            VirtualUser u = sys.getUsers().current();
            String target = a.length > 0 ? a[0] : u.name();
            VirtualUser tu = sys.getUsers().get(target);
            if (tu == null) {
                throw new CmdError("id: '" + target + "': no such user");
            }
            return CommandResult.ok("uid=" + tu.uid() + "(" + tu.name() + ") gid=" + tu.gid() + " groups=" + String.join(",", tu.groups()));
        });

        register("groups", (a, stdin, sys) -> {
            VirtualUser u = sys.getUsers().current();
            String target = a.length > 0 ? a[0] : u.name();
            VirtualUser tu = sys.getUsers().get(target);
            if (tu == null) {
                throw new CmdError("groups: '" + target + "': no such user");
            }
            return CommandResult.ok(String.join(" ", tu.groups()));
        });

        register("chmod", (a, stdin, sys) -> {
            if (a.length < 2) {
                throw new CmdError("chmod: missing operand");
            }
            String mode = a[0];
            int newMode = mode.matches("[0-7]{3,4}") ? Integer.parseInt(mode, 8) : -1;
            for (int i = 1; i < a.length; i++) {
                VfsNode n = sys.resolve(a[i]);
                if (n == null) {
                    throw new CmdError("chmod: cannot access '" + a[i] + "': No such file or directory");
                }
                if (!sys.isRoot() && !sys.currentUser().equals(n.getOwner())) {
                    throw new CmdError("chmod: changing permissions of '" + a[i] + "': Operation not permitted");
                }
                n.setMode(newMode >= 0 ? newMode : applySymbolic(n.getMode(), mode));
            }
            return CommandResult.ok("");
        });

        register("chown", (a, stdin, sys) -> {
            if (a.length < 2) {
                throw new CmdError("chown: missing operand");
            }
            if (!sys.isRoot()) {
                throw new CmdError("chown: changing ownership of '" + a[1] + "': Operation not permitted");
            }
            String spec = a[0];
            String owner = spec;
            String group = null;
            int colon = spec.indexOf(':');
            if (colon >= 0) {
                owner = spec.substring(0, colon);
                group = spec.substring(colon + 1);
            }
            for (int i = 1; i < a.length; i++) {
                VfsNode n = sys.resolve(a[i]);
                if (n == null) {
                    throw new CmdError("chown: cannot access '" + a[i] + "': No such file or directory");
                }
                if (!owner.isEmpty()) {
                    n.setOwner(owner);
                }
                if (group != null && !group.isEmpty()) {
                    n.setGroup(group);
                }
            }
            return CommandResult.ok("");
        });

        register("sudo", (a, stdin, sys) -> {
            if (a.length == 0) {
                throw new CmdError("sudo: missing command");
            }
            VirtualUser u = sys.getUsers().current();
            if (u == null || !u.sudoer()) {
                throw new CmdError("sudo: " + sys.currentUser() + " is not in the sudoers file.");
            }
            Handler h = handlers.get(a[0]);
            if (h == null) {
                return CommandResult.error("sudo: " + a[0] + ": command not found");
            }
            String original = sys.currentUser();
            sys.getUsers().setCurrentUser("root");
            try {
                return h.run(Arrays.copyOfRange(a, 1, a.length), stdin, sys);
            } finally {
                sys.getUsers().setCurrentUser(original);
            }
        });

        register("su", (a, stdin, sys) -> {
            String target = "root";
            for (String x : a) {
                if (!x.startsWith("-")) {
                    target = x;
                    break;
                }
            }
            if (!sys.getUsers().exists(target)) {
                throw new CmdError("su: user " + target + " does not exist");
            }
            sys.pushLogin();
            sys.getUsers().setCurrentUser(target);
            VirtualUser u = sys.getUsers().get(target);
            if (u != null && u.home() != null) {
                sys.setCwd(u.home());
            }
            return CommandResult.ok("");
        });
    }

    private static int applySymbolic(int mode, String spec) {
        String who = "a";
        int opIdx = 0;
        if (!spec.isEmpty() && "ugoa".indexOf(spec.charAt(0)) >= 0) {
            who = String.valueOf(spec.charAt(0));
            opIdx = 1;
        }
        if (opIdx >= spec.length()) {
            throw new CmdError("chmod: invalid mode: '" + spec + "'");
        }
        char op = spec.charAt(opIdx);
        String perms = spec.substring(opIdx + 1);
        int bits = 0;
        for (char p : perms.toCharArray()) {
            if (p == 'r') {
                bits |= 4;
            } else if (p == 'w') {
                bits |= 2;
            } else if (p == 'x') {
                bits |= 1;
            } else {
                throw new CmdError("chmod: invalid mode: '" + spec + "'");
            }
        }
        int result = mode;
        for (int shift : new int[]{6, 3, 0}) {
            boolean applies = who.indexOf('a') >= 0
                    || (shift == 6 && who.indexOf('u') >= 0)
                    || (shift == 3 && who.indexOf('g') >= 0)
                    || (shift == 0 && who.indexOf('o') >= 0);
            if (!applies) {
                continue;
            }
            int cur = (mode >> shift) & 7;
            int nb = op == '+' ? (cur | bits) : op == '-' ? (cur & ~bits) : bits;
            result = (result & ~(7 << shift)) | (nb << shift);
        }
        return result;
    }

    // ---------------- 系统与资源命令 ----------------

    private void registerSystemCommands() {
        register("uname", (a, stdin, sys) -> {
            List<String> args = Arrays.asList(a);
            if (args.contains("-a")) {
                return CommandResult.ok("Linux " + sys.hostname() + " 6.8.0-45-generic #45-Ubuntu SMP x86_64 GNU/Linux");
            }
            if (args.contains("-r")) {
                return CommandResult.ok("6.8.0-45-generic");
            }
            return CommandResult.ok("Linux");
        });

        register("hostname", (a, stdin, sys) -> CommandResult.ok(sys.hostname()));

        register("date", (a, stdin, sys) -> CommandResult.ok(LocalDateTime.now().format(DATE_FMT)));

        register("uptime", (a, stdin, sys) -> {
            double load = sys.cpuUsagePercent() / 20.0;
            return CommandResult.ok(String.format(" 09:30:00 up 2 days,  3:15,  1 user,  load average: %.2f, %.2f, %.2f",
                    load, load * 0.9, load * 0.8));
        });

        register("free", (a, stdin, sys) -> {
            boolean human = Arrays.asList(a).contains("-h");
            long total = (long) sys.memTotalMb();
            long used = (long) sys.memUsedMb();
            long free = total - used;
            return CommandResult.ok(String.format(
                    "               total        used        free\nMem:  %12s %11s %11s\nSwap: %12s %11s %11s\n",
                    human ? humanMb(total) : String.valueOf(total),
                    human ? humanMb(used) : String.valueOf(used),
                    human ? humanMb(free) : String.valueOf(free),
                    human ? "2.0G" : "2048", human ? "0B" : "0", human ? "2.0G" : "2048"));
        });

        register("top", (a, stdin, sys) -> {
            double cpu = sys.cpuUsagePercent();
            double memTotal = sys.memTotalMb();
            double memUsed = sys.memUsedMb();
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("top - %s up 2 days,  3:15,  1 user,  load average: %.2f, %.2f, %.2f%n",
                    LocalDateTime.now().format(DATE_FMT), cpu / 20.0, cpu / 22.0, cpu / 25.0));
            sb.append(String.format("%%Cpu(s): %5.1f us, %5.1f sy,  0.0 ni, %5.1f id%n", cpu * 0.6, cpu * 0.4, 100 - cpu));
            sb.append(String.format("MiB Mem : %8.1f total, %8.1f free, %8.1f used%n", memTotal, memTotal - memUsed, memUsed));
            sb.append("\n    PID USER      PR  NI    VIRT    RES    SHR S  %CPU %MEM     TIME+ COMMAND\n");
            List<SimProcess> procs = sys.getProcesses().getProcesses();
            for (int i = 0; i < Math.min(procs.size(), 10); i++) {
                SimProcess p = procs.get(i);
                sb.append(String.format("%7d %-8s 20   0 102400 %6.0f   8000 S %5.1f %4.1f 0:00.00 %s%n",
                        p.pid(), p.user(), p.mem(), p.cpu(), p.mem() * 100.0 / Math.max(1.0, memTotal), p.command()));
            }
            return CommandResult.ok(sb.toString());
        });

        register("ps", (a, stdin, sys) -> {
            boolean aux = Arrays.asList(a).contains("aux");
            double memTotal = sys.memTotalMb();
            StringBuilder sb = new StringBuilder();
            if (aux) {
                sb.append("USER       PID %CPU %MEM    VSZ   RSS TTY      STAT START   TIME COMMAND\n");
            } else {
                sb.append("    PID TTY          TIME CMD\n");
            }
            for (SimProcess p : sys.getProcesses().getProcesses()) {
                if (aux) {
                    sb.append(String.format("%-10s %6d %4.1f %4.1f 102400 8000 ?       Ss   09:00   0:00 %s%n",
                            p.user(), p.pid(), p.cpu(), p.mem() * 100.0 / Math.max(1.0, memTotal), p.command()));
                } else {
                    sb.append(String.format("%7d ?        00:00:00 %s%n", p.pid(), p.command()));
                }
            }
            return CommandResult.ok(sb.toString());
        });

        register("kill", (a, stdin, sys) -> {
            if (a.length == 0) {
                throw new CmdError("kill: usage: kill <pid>");
            }
            String arg = a[a.length - 1];
            try {
                int pid = Integer.parseInt(arg);
                if (sys.killProcess(pid)) {
                    return CommandResult.ok("");
                }
                throw new CmdError("kill: (" + pid + ") - No such process");
            } catch (NumberFormatException e) {
                throw new CmdError("kill: failed to parse argument: '" + arg + "'");
            }
        });

        register("vmstat", (a, stdin, sys) -> {
            double cpu = sys.cpuUsagePercent();
            double memTotal = sys.memTotalMb();
            double memUsed = sys.memUsedMb();
            double swapUsed = memUsed > memTotal * 0.8 ? memUsed - memTotal * 0.8 : 0;
            return CommandResult.ok(String.format(
                    "procs -----------memory---------- ---swap-- -----io---- -system-- ------cpu-----%n"
                            + " r  b   swpd   free   buff  cache   si   so    bi    bo   in   cs us sy id wa st%n"
                            + " 1  0   %5.0f %6.0f   8000  12000    0    0    10    20  100  150 %2.0f %2.0f %2.0f  0  0%n",
                    swapUsed, memTotal - memUsed, cpu * 0.6, cpu * 0.4, 100 - cpu));
        });

        register("lscpu", (a, stdin, sys) -> {
            int cpus = sys.getResources().getCpuCount();
            StringBuilder sb = new StringBuilder();
            sb.append("Architecture:             x86_64\n");
            sb.append("CPU op-mode(s):           32-bit, 64-bit\n");
            sb.append("CPU(s):                   ").append(cpus).append('\n');
            sb.append("Thread(s) per core:       1\n");
            sb.append("Core(s) per socket:       ").append(cpus).append('\n');
            sb.append("Model name:               Intel(R) Xeon(R) Gold 6230 CPU @ 2.10GHz\n");
            return CommandResult.ok(sb.toString());
        });

        register("lsblk", (a, stdin, sys) -> {
            double sizeG = sys.diskTotalMb() / 1024.0;
            return CommandResult.ok(String.format(
                    "NAME   MAJ:MIN RM   SIZE RO TYPE MOUNTPOINTS%nsda      8:0    0 %6.1fG  0 disk %nsda1     8:1    0 %6.1fG  0 part /%n",
                    sizeG, sizeG));
        });

        register("history", (a, stdin, sys) -> {
            List<String> h = sys.getHistory();
            int end = Math.max(0, h.size() - 1);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < end; i++) {
                sb.append(String.format("%4d  %s%n", i + 1, h.get(i)));
            }
            return CommandResult.ok(sb.toString());
        });
    }

    // ---------------- 服务管理命令 ----------------

    private void registerServiceCommands() {
        register("systemctl", (a, stdin, sys) -> {
            if (a.length == 0) {
                throw new CmdError("systemctl: missing operation");
            }
            String op = a[0];
            if ("status".equals(op)) {
                return systemctlStatus(a, sys);
            }
            if ("start".equals(op) || "stop".equals(op) || "restart".equals(op)) {
                if (a.length < 2) {
                    throw new CmdError("systemctl: missing unit");
                }
                String unit = a[1];
                VirtualServiceManager.ServiceState target = sys.getServices().state(unit);
                if (target == null) {
                    throw new CmdError("Unit " + unit + ".service could not be found.");
                }
                if ("start".equals(op)) {
                    CommandResult conflict = portConflict(sys, target);
                    if (conflict != null) {
                        return conflict;
                    }
                    sys.startService(unit);
                } else if ("stop".equals(op)) {
                    sys.stopService(unit);
                } else {
                    sys.restartService(unit);
                }
                return CommandResult.ok("");
            }
            if ("enable".equals(op) || "disable".equals(op)) {
                if (a.length < 2) {
                    throw new CmdError("systemctl: missing unit");
                }
                VirtualServiceManager.ServiceState st = sys.getServices().state(a[1]);
                if (st == null) {
                    throw new CmdError("Unit " + a[1] + ".service could not be found.");
                }
                st.setEnabled("enable".equals(op));
                return CommandResult.ok("");
            }
            if ("is-active".equals(op)) {
                if (a.length < 2) {
                    throw new CmdError("systemctl: missing unit");
                }
                return sys.isServiceActive(a[1]) ? CommandResult.ok("active") : CommandResult.error("inactive");
            }
            throw new CmdError("systemctl: unknown operation '" + op + "'");
        });

        register("service", (a, stdin, sys) -> {
            if (a.length == 0) {
                StringBuilder sb = new StringBuilder();
                for (VirtualServiceManager.ServiceState st : sys.getServices().list()) {
                    sb.append(" [ ").append(st.isRunning() ? "+" : "-").append(" ]  ").append(st.getName()).append('\n');
                }
                return CommandResult.ok(sb.toString());
            }
            if (a.length < 2) {
                throw new CmdError("service: missing operation");
            }
            String unit = a[0];
            String op = a[1];
            VirtualServiceManager.ServiceState st = sys.getServices().state(unit);
            if (st == null) {
                throw new CmdError("service: unrecognized service '" + unit + "'");
            }
            if ("status".equals(op)) {
                return CommandResult.ok(unit + " is " + (st.isRunning() ? "running" : "not running"));
            }
            if ("start".equals(op)) {
                CommandResult conflict = portConflict(sys, st);
                if (conflict != null) {
                    return conflict;
                }
                sys.startService(unit);
                return CommandResult.ok("Starting " + unit + " ... done");
            }
            if ("stop".equals(op)) {
                sys.stopService(unit);
                return CommandResult.ok("Stopping " + unit + " ... done");
            }
            if ("restart".equals(op)) {
                sys.restartService(unit);
                return CommandResult.ok("Restarting " + unit + " ... done");
            }
            throw new CmdError("service: unsupported operation '" + op + "'");
        });

        register("journalctl", (a, stdin, sys) -> {
            String unit = null;
            int tail = -1;
            for (int i = 0; i < a.length; i++) {
                if ("-u".equals(a[i]) && i + 1 < a.length) {
                    unit = a[++i];
                } else if ("-n".equals(a[i]) && i + 1 < a.length) {
                    tail = Integer.parseInt(a[++i]);
                } else if (a[i].startsWith("-n")) {
                    tail = Integer.parseInt(a[i].substring(2));
                }
            }
            List<VirtualLogManager.LogEntry> entries = sys.getLogs().query(unit);
            int from = tail > 0 ? Math.max(0, entries.size() - tail) : 0;
            StringBuilder sb = new StringBuilder();
            for (int i = from; i < entries.size(); i++) {
                sb.append(entries.get(i).format()).append('\n');
            }
            return CommandResult.ok(sb.toString());
        });
    }

    /** 服务声明的端口已被其他进程占用时返回启动失败结果，否则返回 null。 */
    private static CommandResult portConflict(SimulatedSystem sys, VirtualServiceManager.ServiceState st) {
        for (int port : st.getPorts()) {
            SimProcess owner = sys.getProcesses().findByPort(port);
            if (owner == null) {
                continue;
            }
            boolean own = st.getProcesses().stream().anyMatch(p -> p.equals(owner.command()));
            if (!own) {
                return CommandResult.error("Job for " + st.getName() + ".service failed because the control process exited with error code.\n"
                        + "See \"systemctl status " + st.getName() + ".service\" and \"journalctl -xe\" for details.\n"
                        + "Caused by: java.net.BindException: Address already in use (port " + port
                        + ", pid " + owner.pid() + " " + owner.command() + ")\n");
            }
        }
        return null;
    }

    private CommandResult systemctlStatus(String[] a, SimulatedSystem sys) {
        String unit = a.length > 1 ? a[1] : null;
        if (unit == null) {
            StringBuilder sb = new StringBuilder();
            for (VirtualServiceManager.ServiceState st : sys.getServices().list()) {
                sb.append(st.getName()).append(".service - ").append(st.getDescription()).append('\n');
                sb.append("   Loaded: loaded (/etc/systemd/system/").append(st.getName()).append(".service; enabled)\n");
                sb.append("   Active: ").append(st.isRunning() ? "active (running)" : "inactive (dead)").append('\n');
                sb.append('\n');
            }
            return CommandResult.ok(sb.toString());
        }
        VirtualServiceManager.ServiceState st = sys.getServices().state(unit);
        if (st == null) {
            throw new CmdError("Unit " + unit + ".service could not be found.");
        }
        String health = sys.serviceHealth(unit);
        StringBuilder sb = new StringBuilder();
        sb.append("● ").append(unit).append(".service - ").append(st.getDescription()).append('\n');
        sb.append("   Loaded: loaded (/etc/systemd/system/").append(unit).append(".service; enabled)\n");
        sb.append("   Active: ").append(st.isRunning() ? "active (running)" : "inactive (dead)").append('\n');
        if (st.isRunning()) {
            for (SimProcess p : sys.getProcesses().findByPattern(unit)) {
                sb.append("   Main PID: ").append(p.pid()).append(" (").append(unit).append(")\n");
                break;
            }
        }
        if (st.isRunning() && !st.getPorts().isEmpty()) {
            sb.append("   Listening: ").append(st.getPorts()).append('\n');
        }
        if (health.startsWith("degraded")) {
            sb.append("   Health: degraded（依赖服务未就绪：" + health.substring("degraded:".length()) + "）\n");
        }
        return CommandResult.ok(sb.toString());
    }

    // ---------------- 网络命令 ----------------

    private void registerNetworkCommands() {
        register("ip", (a, stdin, sys) -> {
            StringBuilder sb = new StringBuilder();
            for (VirtualNetworkManager.NetInterface ni : sys.getNetwork().getInterfaces()) {
                String ip = ni.getIp();
                String broadcast = ip.substring(0, ip.lastIndexOf('.') + 1) + "255";
                sb.append("2: ").append(ni.getName()).append(": <BROADCAST,MULTICAST,UP> mtu 1500\n");
                sb.append("    inet ").append(ip).append("/24 brd ").append(broadcast)
                        .append(" scope global ").append(ni.getName()).append('\n');
            }
            return CommandResult.ok(sb.toString());
        });

        register("ss", (a, stdin, sys) -> {
            List<Integer> ports = sys.listeningPorts();
            StringBuilder sb = new StringBuilder();
            sb.append("State      Recv-Q Send-Q Local Address:Port  Peer Address:Port Process\n");
            for (int p : ports) {
                sb.append(String.format("LISTEN     0      128          0.0.0.0:%-14d 0.0.0.0:*%s%n", p, portOwner(sys, p)));
            }
            return CommandResult.ok(sb.toString());
        });

        register("netstat", (a, stdin, sys) -> {
            List<Integer> ports = sys.listeningPorts();
            StringBuilder sb = new StringBuilder();
            sb.append("Active Internet connections (only servers)\nProto Recv-Q Send-Q Local Address           Foreign Address         State       PID/Program name\n");
            for (int p : ports) {
                sb.append(String.format("tcp        0      0 0.0.0.0:%-18d 0.0.0.0:*               LISTEN      %s%n", p, portOwner(sys, p)));
            }
            return CommandResult.ok(sb.toString());
        });

        register("ping", (a, stdin, sys) -> {
            if (a.length == 0) {
                throw new CmdError("ping: usage: ping <host>");
            }
            String host = a[0];
            String ip = resolveTarget(sys, host);
            boolean local = host.equals(sys.hostname()) || host.equals(sys.primaryIp()) || host.equals("localhost");
            if (ip == null && !local) {
                throw new CmdError("ping: " + host + ": Name or service not known");
            }
            if (ip == null) {
                ip = sys.primaryIp();
            }
            if (!local && !sys.isHostReachable(host) && !sys.isHostReachable(ip)) {
                return CommandResult.error("PING " + host + " (" + ip + ") 56(84) bytes of data.\n"
                        + "From " + sys.primaryIp() + " icmp_seq=1 Destination Host Unreachable\n"
                        + "\n--- " + host + " ping statistics ---\n"
                        + "3 packets transmitted, 0 received, +3 errors, 100% packet loss\n");
            }
            double lat = sys.getNetwork().getLatencyMs();
            StringBuilder sb = new StringBuilder();
            sb.append("PING ").append(host).append(" (").append(ip).append(") 56(84) bytes of data.\n");
            for (int i = 1; i <= 3; i++) {
                sb.append(String.format("64 bytes from %s: icmp_seq=%d ttl=64 time=%.2f ms%n", ip, i, lat));
            }
            sb.append("\n--- ").append(host).append(" ping statistics ---\n");
            sb.append("3 packets transmitted, 3 received, 0% packet loss\n");
            return CommandResult.ok(sb.toString());
        });

        register("curl", (a, stdin, sys) -> {
            if (a.length == 0) {
                throw new CmdError("curl: try 'curl --help'");
            }
            String url = a[a.length - 1];
            String rest = url.replaceFirst("^https?://", "");
            int slash = rest.indexOf('/');
            String path = "/";
            if (slash >= 0) {
                path = rest.substring(slash);
                rest = rest.substring(0, slash);
            }
            String host = rest;
            int port = 80;
            int colon = rest.indexOf(':');
            if (colon >= 0) {
                host = rest.substring(0, colon);
                port = Integer.parseInt(rest.substring(colon + 1));
            }
            boolean local = host.equals(sys.hostname()) || host.equals(sys.primaryIp()) || host.equals("localhost") || host.equals("127.0.0.1");
            boolean portOpen;
            if (local) {
                portOpen = sys.listeningPorts().contains(port);
            } else {
                if (sys.resolveHost(host) == null) {
                    throw new CmdError("curl: (6) Could not resolve host: " + host);
                }
                if (!sys.isHostReachable(host)) {
                    throw new CmdError("curl: (28) Failed to connect to " + host + " port " + port + ": Connection timed out");
                }
                portOpen = true;
            }
            if (!portOpen) {
                throw new CmdError("curl: (7) Failed to connect to " + host + " port " + port + ": Connection refused");
            }
            if (local) {
                for (VirtualServiceManager.ServiceState st : sys.getServices().list()) {
                    if (!st.isRunning() || !st.getPorts().contains(port)) {
                        continue;
                    }
                    String health = sys.serviceHealth(st.getName());
                    if (health.startsWith("degraded")) {
                        String dep = health.substring("degraded:".length());
                        return CommandResult.ok("<html><body><h1>500 Internal Server Error</h1>"
                                + "<p>" + st.getName() + ": cannot connect to " + dep
                                + " (connection refused)</p></body></html>");
                    }
                }
            }
            return CommandResult.ok("<html><body><h1>" + host + " - " + (port == 80 ? "nginx" : "service") + "</h1><p>OK</p></body></html>");
        });

        register("nslookup", (a, stdin, sys) -> {
            if (a.length == 0) {
                throw new CmdError("nslookup: missing host");
            }
            String host = a[0];
            String ip = sys.resolveHost(host);
            if (ip == null) {
                return CommandResult.error("** server can't find " + host + ": NXDOMAIN");
            }
            return CommandResult.ok("Server:\t\t127.0.0.53\nAddress:\t127.0.0.53#53\n\nName:\t" + host + "\nAddress: " + ip + "\n");
        });

        register("traceroute", (a, stdin, sys) -> {
            if (a.length == 0) {
                throw new CmdError("traceroute: missing host");
            }
            String host = a[0];
            String ip = resolveTarget(sys, host);
            if (ip == null) {
                throw new CmdError("traceroute: " + host + ": Name or service not known");
            }
            StringBuilder sb = new StringBuilder();
            sb.append("traceroute to ").append(host).append(" (").append(ip).append("), 30 hops max\n");
            sb.append(" 1  ").append(sys.getNetwork().getInterfaces().isEmpty() ? "192.168.10.1"
                    : sys.getNetwork().getInterfaces().get(0).getGateway()).append("  0.50 ms\n");
            if (sys.isHostReachable(host) || sys.isHostReachable(ip)) {
                sb.append(" 2  ").append(ip).append("  1.20 ms\n");
            } else {
                sb.append(" 2  * * *\n");
            }
            return CommandResult.ok(sb.toString());
        });
    }

    // ---------------- 数据库命令（MySQL 模拟） ----------------

    private void registerDatabaseCommands() {
        register("mysql", (a, stdin, sys) -> {
            StringBuilder sql = new StringBuilder();
            for (int i = 0; i < a.length; i++) {
                if ("-e".equals(a[i]) && i + 1 < a.length) {
                    sql.append(a[++i]).append(' ');
                } else if (a[i].startsWith("-e") && a[i].length() > 2) {
                    sql.append(a[i].substring(2)).append(' ');
                }
            }
            if (sql.length() == 0 && stdin != null) {
                sql.append(stdin);
            }
            String s = sql.toString().trim();
            if (s.isEmpty()) {
                return CommandResult.ok("Welcome to the MySQL monitor.  Commands end with ; or \\g.\n"
                        + "Your MySQL connection id is 1\nServer version: 8.0.36 MySQL Community Server\n\n"
                        + "Type 'help;' or '\\h' for help. Type '\\c' to clear the current input statement.\n");
            }
            StringBuilder out = new StringBuilder();
            for (String stmt : s.split(";")) {
                String t = stmt.trim();
                if (t.isEmpty()) {
                    continue;
                }
                String r = SqlEngine.execute(sys.getMysql(), t);
                if (!r.isEmpty()) {
                    out.append(r).append('\n');
                }
            }
            return CommandResult.ok(out.toString());
        });
        register("sql", (a, stdin, sys) -> {
            if (a.length == 0) {
                throw new CmdError("sql: missing statement");
            }
            return CommandResult.ok(SqlEngine.execute(sys.getMysql(), String.join(" ", a)));
        });
    }

    // ---------------- Docker 命令（模拟） ----------------

    private void registerDockerCommands() {
        register("docker", (a, stdin, sys) -> {
            if (a.length == 0) {
                return CommandResult.ok("Usage:  docker [OPTIONS] COMMAND\n\nManagement Commands:\n  network    Manage networks\n  volume     Manage volumes\n\nCommands:\n  ps         List containers\n  images     List images\n  run        Create and run a new container\n  start      Start stopped containers\n  stop       Stop running containers\n  rm         Remove containers\n  logs       Fetch the logs of a container\n  inspect    Display detailed information\n");
            }
            DockerState d = sys.getDocker();
            return switch (a[0]) {
                case "ps" -> dockerPs(d, a);
                case "images" -> dockerImages(d);
                case "run" -> dockerRun(d, a);
                case "stop" -> dockerStop(d, a);
                case "start" -> dockerStart(d, a);
                case "restart" -> dockerRestart(d, a);
                case "stats" -> dockerStats(d, a);
                case "rm" -> dockerRm(d, a);
                case "logs" -> dockerLogs(d, a);
                case "inspect" -> dockerInspect(d, a);
                case "network" -> dockerNetwork(d, a);
                case "volume" -> dockerVolume(d, a);
                default -> CommandResult.error("docker: unknown command: " + a[0]);
            };
        });
    }

    private static CommandResult dockerPs(DockerState d, String[] a) {
        boolean all = false;
        for (String x : a) {
            if ("-a".equals(x)) {
                all = true;
            }
        }
        List<DockerState.Container> list = all ? d.getContainers() : d.running();
        StringBuilder sb = new StringBuilder("CONTAINER ID   IMAGE         COMMAND                  STATUS         PORTS           NAMES\n");
        for (DockerState.Container c : list) {
            sb.append(String.format("%-14s %-13s %-24s %-14s %-15s %s\n",
                    c.getId(), c.getImage(), truncate(c.getCommand(), 24), c.getStatus(), c.getPorts(), c.getName()));
        }
        return CommandResult.ok(sb.toString());
    }

    private static CommandResult dockerImages(DockerState d) {
        StringBuilder sb = new StringBuilder("REPOSITORY   TAG       IMAGE ID       SIZE\n");
        for (DockerState.Image i : d.getImages()) {
            sb.append(String.format("%-12s %-9s %-14s %dMB\n", i.getRepository(), i.getTag(), i.getId(), i.getSizeMb()));
        }
        return CommandResult.ok(sb.toString());
    }

    private static CommandResult dockerRun(DockerState d, String[] a) {
        String name = null;
        String image = null;
        String ports = "";
        for (int i = 0; i < a.length; i++) {
            if ("-d".equals(a[i])) {
                continue;
            }
            if ("--name".equals(a[i]) && i + 1 < a.length) {
                name = a[++i];
            } else if ("-p".equals(a[i]) && i + 1 < a.length) {
                ports = a[++i] + "/tcp";
            } else if ("-v".equals(a[i]) && i + 1 < a.length) {
                i++;
            } else if (a[i].startsWith("-")) {
                continue;
            } else if (image == null) {
                image = a[i];
            }
        }
        if (image == null) {
            return CommandResult.error("docker run: missing image name");
        }
        DockerState.Image img = d.findImage(image);
        if (img == null) {
            return CommandResult.error("Unable to find image '" + image + "' locally");
        }
        String id = "c" + (d.getNextContainerId());
        d.setNextContainerId(d.getNextContainerId() + 1);
        DockerState.Container c = new DockerState.Container();
        c.setId(id);
        c.setName(name == null ? img.getRepository() + "-" + id : name);
        c.setImage(image);
        c.setStatus("Running");
        c.setPorts(ports);
        c.setNetwork("bridge");
        c.setCommand(img.getRepository());
        c.setCpuPercent(1.0);
        c.setMemMb(24);
        d.getContainers().add(c);
        return CommandResult.ok(id + "\n");
    }

    private static CommandResult dockerStop(DockerState d, String[] a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < a.length; i++) {
            DockerState.Container c = d.findContainer(a[i]);
            if (c == null) {
                sb.append("Error response from daemon: No such container: ").append(a[i]).append('\n');
            } else {
                c.setStatus("Exited");
                sb.append(c.getName()).append('\n');
            }
        }
        return CommandResult.ok(sb.toString());
    }

    private static CommandResult dockerStart(DockerState d, String[] a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < a.length; i++) {
            DockerState.Container c = d.findContainer(a[i]);
            if (c == null) {
                sb.append("Error response from daemon: No such container: ").append(a[i]).append('\n');
            } else {
                c.setStatus("Running");
                sb.append(c.getName()).append('\n');
            }
        }
        return CommandResult.ok(sb.toString());
    }

    private static CommandResult dockerRestart(DockerState d, String[] a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < a.length; i++) {
            DockerState.Container c = d.findContainer(a[i]);
            if (c == null) {
                sb.append("Error response from daemon: No such container: ").append(a[i]).append('\n');
            } else {
                c.setStatus("Running");
                sb.append(c.getName()).append('\n');
            }
        }
        return CommandResult.ok(sb.toString());
    }

    private static CommandResult dockerStats(DockerState d, String[] a) {
        boolean all = false;
        for (String x : a) {
            if ("-a".equals(x)) {
                all = true;
            }
        }
        List<DockerState.Container> list = all ? d.getContainers() : d.running();
        StringBuilder sb = new StringBuilder("CONTAINER ID   NAME      CPU %     MEM USAGE / LIMIT   MEM %     NET I/O       BLOCK I/O   PIDS\n");
        for (DockerState.Container c : list) {
            double limit = 2048.0;
            sb.append(String.format("%-14s %-9s %-9.1f %-19s %-9.1f %-13s %-11s %d%n",
                    c.getId(), c.getName(), c.getCpuPercent(),
                    String.format("%.1fMiB / %.1fGiB", c.getMemMb(), limit / 1024.0),
                    c.getMemMb() * 100.0 / limit, "1.2kB / 0B", "0B / 0B", 5));
        }
        return CommandResult.ok(sb.toString());
    }

    private static CommandResult dockerRm(DockerState d, String[] a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < a.length; i++) {
            DockerState.Container c = d.findContainer(a[i]);
            if (c == null) {
                sb.append("Error response from daemon: No such container: ").append(a[i]).append('\n');
            } else {
                d.getContainers().remove(c);
                sb.append(a[i]).append('\n');
            }
        }
        return CommandResult.ok(sb.toString());
    }

    private static CommandResult dockerLogs(DockerState d, String[] a) {
        if (a.length < 2) {
            return CommandResult.error("docker logs: requires a container");
        }
        DockerState.Container c = d.findContainer(a[a.length - 1]);
        if (c == null) {
            return CommandResult.error("Error response from daemon: No such container: " + a[a.length - 1]);
        }
        return CommandResult.ok("2026-12-17T09:00:00Z " + c.getName() + " starting...\n"
                + "2026-12-17T09:00:01Z " + c.getName() + " ready.\n");
    }

    private static CommandResult dockerInspect(DockerState d, String[] a) {
        if (a.length < 2) {
            return CommandResult.error("docker inspect: requires a container");
        }
        DockerState.Container c = d.findContainer(a[a.length - 1]);
        if (c == null) {
            return CommandResult.error("Error: No such object: " + a[a.length - 1]);
        }
        return CommandResult.ok("[\n  {\n    \"Id\": \"" + c.getId() + "\",\n    \"Name\": \"/" + c.getName() + "\",\n"
                + "    \"State\": { \"Status\": \"" + c.getStatus() + "\" },\n"
                + "    \"Config\": { \"Image\": \"" + c.getImage() + "\" }\n  }\n]\n");
    }

    private static CommandResult dockerNetwork(DockerState d, String[] a) {
        StringBuilder sb = new StringBuilder("NETWORK ID     NAME      DRIVER    SCOPE\n");
        for (DockerState.Net n : d.getNetworks()) {
            sb.append(String.format("%-14s %-9s %-9s local\n", "net-" + n.getName().hashCode(), n.getName(), n.getDriver()));
        }
        return CommandResult.ok(sb.toString());
    }

    private static CommandResult dockerVolume(DockerState d, String[] a) {
        StringBuilder sb = new StringBuilder("DRIVER    VOLUME NAME\n");
        for (DockerState.Volume v : d.getVolumes()) {
            sb.append("local     ").append(v.getName()).append('\n');
        }
        return CommandResult.ok(sb.toString());
    }

    private static String truncate(String s, int n) {
        return s.length() <= n ? s : s.substring(0, n);
    }

    // ---------------- Java / JVM 命令 ----------------

    private void registerJavaCommands() {
        register("jps", (a, stdin, sys) -> {
            List<SimProcess> javaProcs = sys.getProcesses().findByPattern("java");
            List<SimProcess> appProcs = sys.getProcesses().getProcesses().stream()
                    .filter(p -> p.command().contains("-service") || p.command().contains("-app") || p.command().contains("his-app"))
                    .toList();
            StringBuilder sb = new StringBuilder();
            for (SimProcess p : javaProcs) {
                sb.append(p.pid()).append(" ").append(p.command()).append('\n');
            }
            for (SimProcess p : appProcs) {
                if (javaProcs.stream().noneMatch(j -> j.pid() == p.pid())) {
                    sb.append(p.pid()).append(" ").append(p.command()).append('\n');
                }
            }
            return CommandResult.ok(sb.length() == 0 ? "" : sb.toString());
        });

        register("jstat", (a, stdin, sys) -> {
            int pid = pidArg(a);
            if (pid < 0) {
                return CommandResult.error("jstat: invalid pid");
            }
            return CommandResult.ok(" S0C    S1C    S0U    S1U      EC       EU        OC         OU       MC     MU\n"
                    + " 512.0  512.0   0.0   256.0  4096.0   1024.0   16384.0   4096.0   7168.0 5120.0\n");
        });

        register("jmap", (a, stdin, sys) -> {
            return CommandResult.ok("Heap Configuration:\n   MinHeapFreeRatio = 40\n   MaxHeapFreeRatio = 70\n   MaxHeapSize = 2147483648 (2048.0MB)\n\nHeap Usage:\n   Used = 512.0MB\n   Committed = 1024.0MB\n");
        });

        register("jstack", (a, stdin, sys) -> {
            int pid = pidArg(a);
            if (pid < 0) {
                return CommandResult.error("jstack: invalid pid");
            }
            return CommandResult.ok("Full thread dump Java HotSpot(TM) 64-Bit Server VM (17.0.9+11):\n\n"
                    + "\"main\" #1 prio=5 os_prio=0 tid=0x00007f nid=0x1 runnable [0x00007f]\n"
                    + "   java.lang.Thread.State: RUNNABLE\n        at org.springframework.boot.SpringApplication.run(SpringApplication.java:1300)\n");
        });

        register("jar", (a, stdin, sys) -> {
            if (a.length == 0) {
                throw new CmdError("jar: missing arguments");
            }
            if ("tf".equals(a[0]) && a.length > 1) {
                return CommandResult.ok("META-INF/MANIFEST.MF\norg/springframework/boot/loader/JarLauncher.class\nBOOT-INF/classes/com/medops/app/Application.class\n");
            }
            return CommandResult.error("jar: unsupported option " + a[0]);
        });

        register("java", (a, stdin, sys) -> {
            // java -jar app.jar 启动应用
            boolean jar = false;
            String jarFile = null;
            for (int i = 0; i < a.length; i++) {
                if ("-jar".equals(a[i]) && i + 1 < a.length) {
                    jar = true;
                    jarFile = a[++i];
                }
            }
            if (jar && jarFile != null) {
                int port = jarPort(sys, jarFile);
                SimProcess owner = sys.getProcesses().findByPort(port);
                if (owner != null) {
                    if (!isSameApp(owner.command(), jarFile)) {
                        return CommandResult.error("APPLICATION FAILED TO START\n"
                                + "Description:\n\nWeb server failed to start. Port " + port
                                + " was already in use.\n\nAction:\n\nIdentify and stop the process that's listening on port "
                                + port + " or configure this application to listen on another port.\n");
                    }
                    // 同一应用的旧实例：替换为新进程，端口归属保持唯一（服务本身仍在运行）
                    sys.getProcesses().kill(owner.pid());
                }
                SimProcess p = sys.getProcesses().spawn(sys.currentUser(), 4.0, 512, "java -jar " + jarFile, port);
                sys.getLogs().append("app", "Started " + jarFile + " (pid=" + p.pid() + ", port=" + port + ").");
                return CommandResult.ok("Starting application on port " + port + " ...\n");
            }
            return CommandResult.ok("openjdk version \"17.0.9\" 2023-10-17\nOpenJDK Runtime Environment (build 17.0.9+11)\n");
        });
    }

    private static int pidArg(String[] a) {
        for (String x : a) {
            if (x.matches("\\d+")) {
                return Integer.parseInt(x);
            }
        }
        return -1;
    }

    // ---------------- 终端命令 ----------------

    private void registerTerminalCommands() {
        register("clear", (a, stdin, sys) -> CommandResult.ok(""));
        register("exit", (a, stdin, sys) -> CommandResult.ok(sys.popLogin() ? "logout\n" : ""));
        register("help", (a, stdin, sys) -> {
            List<String> names = commandNames();
            StringBuilder sb = new StringBuilder();
            sb.append("MedOps Lab 模拟环境可用命令：\n");
            for (int i = 0; i < names.size(); i++) {
                sb.append(String.format("%-16s", names.get(i)));
                if ((i + 1) % 5 == 0) {
                    sb.append('\n');
                }
            }
            sb.append('\n');
            sb.append("提示：支持管道 | 与重定向 >、>>。所有命令仅在虚拟系统中执行。\n");
            return CommandResult.ok(sb.toString());
        });
    }
}
