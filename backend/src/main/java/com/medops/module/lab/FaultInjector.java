package com.medops.module.lab;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medops.module.lab.sim.SimulatedSystem;
import com.medops.module.lab.sim.VfsNode;

/**
 * 故障注入器：根据任务的 initial_state（JSON 操作序列）改造初始模拟系统状态。
 */
public final class FaultInjector {

    private FaultInjector() {
    }

    public static void apply(SimulatedSystem sys, String initialStateJson, ObjectMapper om) {
        if (initialStateJson == null || initialStateJson.isBlank()) {
            return;
        }
        try {
            JsonNode arr = om.readTree(initialStateJson);
            if (!arr.isArray()) {
                return;
            }
            for (JsonNode op : arr) {
                applyOp(sys, op);
            }
        } catch (Exception ignored) {
            // 注入失败不阻断会话创建
        }
    }

    private static void applyOp(SimulatedSystem sys, JsonNode op) {
        String kind = op.path("op").asText();
        switch (kind) {
            case "stop_service" -> sys.stopService(op.path("name").asText());
            case "start_service" -> sys.startService(op.path("name").asText());
            case "spawn_process" -> sys.getProcesses().spawn("root",
                    op.path("cpu").asDouble(50), op.path("mem").asDouble(100), op.path("command").asText());
            case "write_file" -> writeFile(sys, op);
            case "device_down" -> sys.getTopology().setStatus(op.path("name").asText(), "DOWN");
            case "device_up" -> sys.getTopology().setStatus(op.path("name").asText(), "UP");
            case "docker_stop" -> {
                var c = sys.getDocker().findContainer(op.path("name").asText());
                if (c != null) {
                    c.setStatus("Exited");
                }
            }
            case "mysql_drop_database" -> sys.getMysql().getDatabases().remove(op.path("name").asText());
            default -> {
            }
        }
    }

    private static void writeFile(SimulatedSystem sys, JsonNode op) {
        String path = op.path("path").asText();
        if (path.isBlank()) {
            return;
        }
        VfsNode parent = sys.resolve(sys.parent(path));
        if (parent == null || !parent.isDirectory()) {
            return;
        }
        String content = op.has("content") ? op.path("content").asText() : "";
        String owner = op.has("owner") ? op.path("owner").asText() : "root";
        int mode = op.has("mode") ? Integer.parseInt(op.path("mode").asText(), 8) : 0644;
        long sizeMb = op.path("size_mb").asLong(0);
        VfsNode file = VfsNode.file(sys.basename(path), content, owner, "root", mode);
        if (sizeMb > 0) {
            file.setContent("");
            file.setDeclaredSize(sizeMb * 1024L * 1024L);
        }
        parent.addChild(file);
    }
}
