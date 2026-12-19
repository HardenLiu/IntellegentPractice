package com.medops.module.lab;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medops.module.lab.sim.MysqlState;
import com.medops.module.lab.sim.SimulatedSystem;
import com.medops.module.lab.sim.VfsNode;

import java.util.ArrayList;
import java.util.List;

/**
 * 状态条件评估器：根据任务的 target_state（JSON 条件数组）判断最终系统状态是否达标。
 */
public final class ConditionEvaluator {

    private ConditionEvaluator() {
    }

    public static final class ConditionResult {
        public final String description;
        public final boolean met;

        ConditionResult(String description, boolean met) {
            this.description = description;
            this.met = met;
        }
    }

    public static List<ConditionResult> evaluate(SimulatedSystem sys, String targetStateJson, ObjectMapper om) {
        List<ConditionResult> results = new ArrayList<>();
        if (targetStateJson == null || targetStateJson.isBlank()) {
            return results;
        }
        try {
            JsonNode arr = om.readTree(targetStateJson);
            if (!arr.isArray()) {
                return results;
            }
            for (JsonNode c : arr) {
                results.add(evaluateOne(sys, c));
            }
        } catch (Exception ignored) {
            // 解析失败视为无条件
        }
        return results;
    }

    private static ConditionResult evaluateOne(SimulatedSystem sys, JsonNode c) {
        String type = c.path("type").asText();
        switch (type) {
            case "service" -> {
                String name = c.path("name").asText();
                boolean active = "active".equals(c.path("state").asText());
                boolean met = sys.isServiceActive(name) == active;
                return new ConditionResult(name + " 服务应" + (active ? "处于运行状态" : "处于停止状态"), met);
            }
            case "process" -> {
                String name = c.path("name").asText();
                boolean running = c.path("running").asBoolean(true);
                boolean found = !sys.getProcesses().findByPattern(name).isEmpty();
                return new ConditionResult(name + " 进程应" + (running ? "正在运行" : "已停止"), found == running);
            }
            case "port" -> {
                int port = c.path("port").asInt();
                boolean listening = c.path("listening").asBoolean(true);
                boolean met = sys.listeningPorts().contains(port) == listening;
                return new ConditionResult("端口 " + port + " 应" + (listening ? "处于监听状态" : "关闭监听"), met);
            }
            case "service_health" -> {
                String name = c.path("name").asText();
                String health = c.path("health").asText("healthy");
                boolean met = health.equals(sys.serviceHealth(name));
                return new ConditionResult(name + " 服务应恢复为健康状态", met);
            }
            case "file" -> {
                String path = c.path("path").asText();
                boolean exists = c.path("exists").asBoolean(true);
                boolean met = (sys.resolve(path) != null) == exists;
                return new ConditionResult("路径 " + path + " 应" + (exists ? "存在" : "不存在"), met);
            }
            case "file_mode" -> {
                String path = c.path("path").asText();
                String mode = c.path("mode").asText();
                VfsNode n = sys.resolve(path);
                boolean met = n != null && mode.equals(n.modeOctal());
                return new ConditionResult(path + " 权限应为 " + mode, met);
            }
            case "file_content" -> {
                String path = c.path("path").asText();
                String contains = c.path("contains").asText();
                VfsNode n = sys.resolve(path);
                boolean met = n != null && n.getContent() != null && n.getContent().contains(contains);
                return new ConditionResult(path + " 内容应包含 " + contains, met);
            }
            case "mysql_database" -> {
                String name = c.path("name").asText();
                boolean exists = c.path("exists").asBoolean(true);
                boolean met = sys.getMysql().database(name) != null;
                return new ConditionResult("数据库 " + name + " 应" + (exists ? "存在" : "不存在"), met == exists);
            }
            case "mysql_table" -> {
                String database = c.path("database").asText();
                String name = c.path("name").asText();
                boolean exists = c.path("exists").asBoolean(true);
                boolean met = sys.getMysql().table(database, name) != null;
                return new ConditionResult("表 " + database + "." + name + " 应" + (exists ? "存在" : "不存在"), met == exists);
            }
            case "mysql_user" -> {
                String name = c.path("name").asText();
                boolean exists = c.path("exists").asBoolean(true);
                // GRANT 记录的用户键形如 app_user@%，按用户部分匹配
                boolean found = sys.getMysql().getUsers().keySet().stream()
                        .anyMatch(k -> k.equals(name) || k.startsWith(name + "@"));
                return new ConditionResult("数据库用户 " + name + " 应" + (exists ? "存在" : "不存在"), found == exists);
            }
            case "mysql_row" -> {
                String database = c.path("database").asText();
                String table = c.path("table").asText();
                String column = c.path("column").asText();
                String value = c.path("value").asText();
                boolean exists = c.path("exists").asBoolean(true);
                boolean found = rowExists(sys.getMysql(), database, table, column, value);
                return new ConditionResult("表 " + database + "." + table + " 中 " + column + "=" + value + " 的记录应" + (exists ? "存在" : "不存在"), found == exists);
            }
            case "docker_container" -> {
                String name = c.path("name").asText();
                boolean running = c.path("running").asBoolean(true);
                var container = sys.getDocker().findContainer(name);
                boolean isRunning = container != null && "Running".equals(container.getStatus());
                return new ConditionResult("容器 " + name + " 应" + (running ? "正在运行" : "停止/移除"), isRunning == running);
            }
            case "topology_device" -> {
                String name = c.path("name").asText();
                String status = c.path("status").asText("UP");
                boolean met = sys.getTopology().isUp(name) == "UP".equals(status);
                return new ConditionResult("网络设备 " + name + " 应处于 " + status + " 状态", met);
            }
            default -> {
                return new ConditionResult("未知条件", true);
            }
        }
    }

    private static boolean rowExists(MysqlState mysql, String database, String table, String column, String value) {
        MysqlState.Table t = mysql.table(database, table);
        if (t == null) {
            return false;
        }
        int ci = t.getColumns().indexOf(column);
        if (ci < 0) {
            return false;
        }
        return t.getRows().stream().anyMatch(r -> r.size() > ci && value.equals(r.get(ci)));
    }
}
