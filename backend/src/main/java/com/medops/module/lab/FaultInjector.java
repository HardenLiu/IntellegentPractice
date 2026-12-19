package com.medops.module.lab;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medops.module.lab.sim.SimulatedSystem;
import com.medops.module.lab.sim.VfsNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 故障注入器：根据任务的 initial_state（JSON 操作序列）改造初始模拟系统状态。
 * 注入失败只记录告警、不阻断会话创建，但必须可见：任务描述里的故障若没注入成功，
 * 学员看到的就是「描述里有、实际不存在」的环境。
 */
public final class FaultInjector {

    private static final Logger log = LoggerFactory.getLogger(FaultInjector.class);

    private FaultInjector() {
    }

    public static void apply(SimulatedSystem sys, String initialStateJson, ObjectMapper om) {
        if (initialStateJson == null || initialStateJson.isBlank()) {
            return;
        }
        try {
            JsonNode arr = om.readTree(initialStateJson);
            if (!arr.isArray()) {
                log.warn("任务初始状态不是 JSON 数组，已跳过注入: {}", initialStateJson);
                return;
            }
            for (JsonNode op : arr) {
                applyOp(sys, op);
            }
        } catch (Exception e) {
            log.warn("解析任务初始状态失败，已跳过注入: {}", e.getMessage());
        }
    }

    private static void applyOp(SimulatedSystem sys, JsonNode op) {
        String kind = op.path("op").asText();
        switch (kind) {
            case "stop_service" -> {
                String name = op.path("name").asText();
                if (sys.getServices().state(name) == null) {
                    log.warn("故障注入引用了不存在的服务: {}", name);
                }
                sys.stopService(name);
            }
            case "start_service" -> sys.startService(op.path("name").asText());
            case "spawn_process" -> sys.spawnFaultProcess(op.path("command").asText(),
                    op.path("cpu").asDouble(50), op.path("mem").asDouble(100), op.path("port").asInt(0));
            case "write_file" -> writeFile(sys, op);
            case "device_down" -> setDevice(sys, op, "DOWN");
            case "device_up" -> setDevice(sys, op, "UP");
            case "docker_stop" -> {
                String name = op.path("name").asText();
                var c = sys.getDocker().findContainer(name);
                if (c == null) {
                    log.warn("故障注入引用了不存在的容器: {}", name);
                } else {
                    c.setStatus("Exited");
                }
            }
            case "mysql_drop_database" -> {
                String name = op.path("name").asText();
                if (sys.getMysql().getDatabases().remove(name) == null) {
                    log.warn("故障注入引用了不存在的数据库: {}", name);
                }
            }
            default -> log.warn("未知的故障注入操作: {}", kind);
        }
    }

    private static void setDevice(SimulatedSystem sys, JsonNode op, String status) {
        String name = op.path("name").asText();
        if (sys.getTopology().find(name) == null) {
            log.warn("故障注入引用了不存在的网络设备: {}", name);
        }
        sys.getTopology().setStatus(name, status);
    }

    private static void writeFile(SimulatedSystem sys, JsonNode op) {
        String path = op.path("path").asText();
        if (path.isBlank()) {
            log.warn("故障注入 write_file 缺少 path");
            return;
        }
        VfsNode parent = sys.resolve(sys.parent(path));
        if (parent == null || !parent.isDirectory()) {
            log.warn("故障注入 write_file 的父目录不存在，文件未创建: {}", path);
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
