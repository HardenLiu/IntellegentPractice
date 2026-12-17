package com.medops.module.lab.sim;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MySQL 模拟状态：内存数据库/表/行，供 SQL 引擎与 mysql 命令操作（不访问真实数据库）。
 */
@Data
@NoArgsConstructor
public class MysqlState {

    private String currentDatabase = "mysql";
    private Map<String, Database> databases = new LinkedHashMap<>();
    private Map<String, String> users = new LinkedHashMap<>(); // user -> 逗号分隔权限

    @Data
    @NoArgsConstructor
    public static class Database {
        private String name;
        private Map<String, Table> tables = new LinkedHashMap<>();
    }

    @Data
    @NoArgsConstructor
    public static class Table {
        private String name;
        private List<String> columns = new ArrayList<>();
        private List<List<String>> rows = new ArrayList<>();
    }

    public Database database(String name) {
        return databases.get(name);
    }

    public Table table(String database, String table) {
        Database db = databases.get(database);
        return db == null ? null : db.getTables().get(table);
    }

    public void putTable(String database, Table table) {
        databases.computeIfAbsent(database, k -> {
            Database d = new Database();
            d.setName(k);
            return d;
        }).getTables().put(table.getName(), table);
    }
}
