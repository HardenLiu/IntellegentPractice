package com.medops.module.lab.sim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.List;
import java.util.Set;

/**
 * SQL 模拟执行引擎：在内存 MysqlState 上执行受限 SQL 子集。
 * 支持 DDL（CREATE/DROP DATABASE/TABLE）、DML（INSERT/SELECT/UPDATE/DELETE）、JOIN、授权。
 */
public final class SqlEngine {

    private SqlEngine() {
    }

    public static String execute(MysqlState state, String sql) {
        String s = sql.trim();
        if (s.endsWith(";")) {
            s = s.substring(0, s.length() - 1).trim();
        }
        if (s.isEmpty()) {
            return "";
        }
        String u = s.toUpperCase();
        try {
            if (u.startsWith("CREATE DATABASE")) {
                return createDatabase(state, s);
            }
            if (u.startsWith("USE ")) {
                return useDatabase(state, s);
            }
            if (u.equals("SHOW DATABASES")) {
                return showDatabases(state);
            }
            if (u.startsWith("SHOW TABLES")) {
                return showTables(state);
            }
            if (u.startsWith("SHOW GRANTS")) {
                return showGrants(state);
            }
            if (u.startsWith("DESCRIBE ") || u.startsWith("DESC ")) {
                return describe(state, s);
            }
            if (u.startsWith("CREATE TABLE")) {
                return createTable(state, s);
            }
            if (u.startsWith("DROP TABLE")) {
                return dropTable(state, s);
            }
            if (u.startsWith("INSERT")) {
                return insert(state, s);
            }
            if (u.startsWith("SELECT")) {
                return select(state, s);
            }
            if (u.startsWith("UPDATE")) {
                return update(state, s);
            }
            if (u.startsWith("DELETE")) {
                return delete(state, s);
            }
            if (u.startsWith("GRANT")) {
                return grant(state, s);
            }
        } catch (RuntimeException e) {
            return "ERROR 1064 (42000): " + e.getMessage();
        }
        return "ERROR 1064 (42000): You have an error in your SQL syntax near '" + trunc(s, 30) + "'";
    }

    private static String createDatabase(MysqlState state, String s) {
        String name = token(s, "CREATE DATABASE");
        if (name == null || name.isEmpty()) {
            throw new RuntimeException("syntax error in CREATE DATABASE");
        }
        if (state.getDatabases().containsKey(name)) {
            return "ERROR 1007 (HY000): Can't create database '" + name + "'; database exists";
        }
        MysqlState.Database db = new MysqlState.Database();
        db.setName(name);
        state.getDatabases().put(name, db);
        return "Query OK, 1 row affected";
    }

    private static String useDatabase(MysqlState state, String s) {
        String name = token(s, "USE").replace("`", "");
        if (!state.getDatabases().containsKey(name)) {
            return "ERROR 1049 (42000): Unknown database '" + name + "'";
        }
        state.setCurrentDatabase(name);
        return "Database changed";
    }

    private static String showDatabases(MysqlState state) {
        StringBuilder sb = new StringBuilder("Database\n");
        for (String name : state.getDatabases().keySet()) {
            sb.append(name).append('\n');
        }
        return sb.toString();
    }

    private static String showTables(MysqlState state) {
        MysqlState.Database db = state.database(state.getCurrentDatabase());
        StringBuilder sb = new StringBuilder("Tables_in_" + state.getCurrentDatabase() + "\n");
        if (db != null) {
            for (String t : db.getTables().keySet()) {
                sb.append(t).append('\n');
            }
        }
        return sb.toString();
    }

    private static String showGrants(MysqlState state) {
        StringBuilder sb = new StringBuilder("Grants for current user\n");
        if (state.getUsers().isEmpty()) {
            sb.append("GRANT USAGE ON *.* TO 'root'@'localhost'\n");
        }
        for (Map.Entry<String, String> e : state.getUsers().entrySet()) {
            sb.append("GRANT ").append(e.getValue()).append(" TO '").append(e.getKey()).append("'\n");
        }
        return sb.toString();
    }

    private static String describe(MysqlState state, String s) {
        String name = token(s, "DESCRIBE");
        if (name == null) {
            name = token(s, "DESC");
        }
        MysqlState.Table t = state.table(state.getCurrentDatabase(), name.replace("`", ""));
        if (t == null) {
            return "ERROR 1146 (42S02): Table '" + state.getCurrentDatabase() + "." + name + "' doesn't exist";
        }
        StringBuilder sb = new StringBuilder("Field\tType\tNull\n");
        for (String c : t.getColumns()) {
            sb.append(c).append("\tvarchar(255)\tYES\n");
        }
        return sb.toString();
    }

    private static String createTable(MysqlState state, String s) {
        // CREATE TABLE name (col type, col type, ...)
        int lp = s.indexOf('(');
        int rp = s.lastIndexOf(')');
        if (lp < 0 || rp < 0) {
            throw new RuntimeException("syntax error in CREATE TABLE");
        }
        String name = s.substring("CREATE TABLE".length(), lp).trim().replace("`", "");
        MysqlState.Table table = new MysqlState.Table();
        table.setName(name);
        for (String colDef : s.substring(lp + 1, rp).split(",")) {
            String col = colDef.trim().split("\\s+")[0].replace("`", "");
            table.getColumns().add(col);
        }
        state.putTable(state.getCurrentDatabase(), table);
        return "Query OK, 0 rows affected";
    }

    private static String dropTable(MysqlState state, String s) {
        String name = token(s, "DROP TABLE").replace("`", "");
        MysqlState.Database db = state.database(state.getCurrentDatabase());
        if (db == null || db.getTables().remove(name) == null) {
            return "ERROR 1051 (42S02): Unknown table '" + name + "'";
        }
        return "Query OK, 0 rows affected";
    }

    private static String insert(MysqlState state, String s) {
        int vp = s.indexOf("VALUES");
        if (vp < 0) {
            throw new RuntimeException("syntax error in INSERT");
        }
        String head = s.substring("INSERT INTO".length(), vp).trim();
        String name;
        List<String> cols;
        int lp = head.indexOf('(');
        int rp = head.indexOf(')');
        if (lp >= 0 && rp > lp) {
            name = head.substring(0, lp).trim().replace("`", "");
            cols = new ArrayList<>();
            for (String c : head.substring(lp + 1, rp).split(",")) {
                cols.add(c.trim().replace("`", "").replace("'", ""));
            }
        } else {
            name = head.replace("`", "");
            cols = null;
        }
        MysqlState.Table t = state.table(state.getCurrentDatabase(), name);
        if (t == null) {
            return "ERROR 1146 (42S02): Table '" + name + "' doesn't exist";
        }
        if (cols == null) {
            cols = t.getColumns();
        }
        int vlp = s.indexOf('(', vp);
        int vrp = s.indexOf(')', vlp);
        List<String> values = new ArrayList<>();
        for (String v : s.substring(vlp + 1, vrp).split(",")) {
            values.add(v.trim().replace("'", ""));
        }
        List<String> row = new ArrayList<>();
        for (int i = 0; i < t.getColumns().size(); i++) {
            int idx = cols.indexOf(t.getColumns().get(i));
            row.add(idx >= 0 && idx < values.size() ? values.get(idx) : "");
        }
        t.getRows().add(row);
        return "Query OK, 1 row affected";
    }

    private static String select(MysqlState state, String s) {
        String body = s.substring("SELECT".length()).trim();
        String fromPart = null;
        String wherePart = null;
        String orderPart = null;
        String limitPart = null;
        int fromIdx = indexOfWord(body, "FROM");
        if (fromIdx < 0) {
            throw new RuntimeException("syntax error in SELECT");
        }
        String colsStr = body.substring(0, fromIdx).trim();
        String rest = body.substring(fromIdx + "FROM".length()).trim();
        String[] clauses = splitClauses(rest);
        fromPart = clauses[0];
        wherePart = clauses[1];
        orderPart = clauses[2];
        limitPart = clauses[3];

        // FROM a JOIN b ON a.col=b.col
        List<String> tables = new ArrayList<>();
        String joinTable = null;
        String joinOn = null;
        int joinIdx = indexOfWord(fromPart, "JOIN");
        if (joinIdx >= 0) {
            tables.add(fromPart.substring(0, joinIdx).trim());
            String joinRest = fromPart.substring(joinIdx + "JOIN".length()).trim();
            int onIdx = indexOfWord(joinRest, "ON");
            if (onIdx >= 0) {
                joinTable = joinRest.substring(0, onIdx).trim();
                joinOn = joinRest.substring(onIdx + "ON".length()).trim();
            }
        } else {
            tables.add(fromPart.trim());
        }

        MysqlState.Table left = state.table(state.getCurrentDatabase(), clean(tables.get(0)));
        if (left == null) {
            return "ERROR 1146 (42S02): Table '" + tables.get(0) + "' doesn't exist";
        }
        MysqlState.Table right = joinTable == null ? null : state.table(state.getCurrentDatabase(), clean(joinTable));

        boolean selectAll = colsStr.equals("*");
        List<String> selectCols = selectAll ? new ArrayList<>(left.getColumns()) : splitCols(colsStr);

        List<List<String>> result = new ArrayList<>();
        List<String> resultCols = new ArrayList<>(selectCols);
        if (right != null) {
            for (String c : right.getColumns()) {
                if (resultCols.stream().noneMatch(x -> bare(x).equals(c))) {
                    resultCols.add(c);
                }
            }
        }

        if (right == null) {
            for (List<String> row : left.getRows()) {
                if (matches(row, left, wherePart)) {
                    result.add(project(row, left, selectAll, selectCols));
                }
            }
        } else {
            for (List<String> lrow : left.getRows()) {
                for (List<String> rrow : right.getRows()) {
                    if (joinMatch(lrow, left, rrow, right, joinOn)) {
                        List<String> merged = new ArrayList<>(project(lrow, left, true, left.getColumns()));
                        merged.addAll(project(rrow, right, true, right.getColumns()));
                        if (wherePart == null || matchesRow(merged, resultCols, wherePart)) {
                            result.add(merged);
                        }
                    }
                }
            }
        }

        if (orderPart != null) {
            String orderCol = orderPart.replace("DESC", "").replace("ASC", "").trim();
            int oi = resultCols.indexOf(clean(orderCol));
            if (oi < 0) {
                for (int i = 0; i < resultCols.size(); i++) {
                    if (bare(resultCols.get(i)).equals(bare(orderCol))) {
                        oi = i;
                        break;
                    }
                }
            }
            boolean desc = orderPart.toUpperCase().contains("DESC");
            if (oi >= 0) {
                int fi = oi;
                result.sort(Comparator.comparing(r -> r.get(fi)));
                if (desc) {
                    result.sort(Comparator.comparing((List<String> r) -> r.get(fi)).reversed());
                }
            }
        }
        if (limitPart != null) {
            int n = Integer.parseInt(limitPart.trim());
            result = result.subList(0, Math.min(n, result.size()));
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.join("\t", resultCols)).append('\n');
        for (List<String> row : result) {
            sb.append(String.join("\t", row)).append('\n');
        }
        sb.append(result.size()).append(" row(s) in set");
        return sb.toString();
    }

    private static String update(MysqlState state, String s) {
        int setIdx = indexOfWord(s, "SET");
        String name = s.substring("UPDATE".length(), setIdx).trim().replace("`", "");
        MysqlState.Table t = state.table(state.getCurrentDatabase(), name);
        if (t == null) {
            return "ERROR 1146 (42S02): Table '" + name + "' doesn't exist";
        }
        String rest = s.substring(setIdx + "SET".length()).trim();
        String setPart = rest;
        String wherePart = null;
        int wIdx = indexOfWord(rest, "WHERE");
        if (wIdx >= 0) {
            setPart = rest.substring(0, wIdx).trim();
            wherePart = rest.substring(wIdx + "WHERE".length()).trim();
        }
        List<String[]> assignments = new ArrayList<>();
        for (String asg : setPart.split(",")) {
            int eq = asg.indexOf('=');
            assignments.add(new String[]{asg.substring(0, eq).trim().replace("`", ""), asg.substring(eq + 1).trim().replace("'", "")});
        }
        int affected = 0;
        for (List<String> row : t.getRows()) {
            if (wherePart == null || matches(row, t, wherePart)) {
                for (String[] asg : assignments) {
                    int ci = t.getColumns().indexOf(asg[0]);
                    if (ci >= 0) {
                        row.set(ci, asg[1]);
                    }
                }
                affected++;
            }
        }
        return "Query OK, " + affected + " row(s) affected";
    }

    private static String delete(MysqlState state, String s) {
        String name;
        String cond;
        int wIdx = indexOfWord(s, "WHERE");
        if (wIdx >= 0) {
            name = s.substring("DELETE FROM".length(), wIdx).trim().replace("`", "");
            cond = s.substring(wIdx + "WHERE".length()).trim();
        } else {
            name = s.substring("DELETE FROM".length()).trim().replace("`", "");
            cond = null;
        }
        MysqlState.Table t = state.table(state.getCurrentDatabase(), name);
        if (t == null) {
            return "ERROR 1146 (42S02): Table '" + name + "' doesn't exist";
        }
        final String where = cond;
        int before = t.getRows().size();
        t.getRows().removeIf(row -> where == null || matches(row, t, where));
        return "Query OK, " + (before - t.getRows().size()) + " row(s) affected";
    }

    private static String grant(MysqlState state, String s) {
        // GRANT ALL ON db.* TO 'user'@'host'
        int onIdx = indexOfWord(s, "ON");
        int toIdx = indexOfWord(s, "TO");
        String priv = s.substring("GRANT".length(), onIdx).trim();
        String user = s.substring(toIdx + "TO".length()).trim().replace("'", "").replace("`", "");
        state.getUsers().put(user, priv);
        return "Query OK, 0 rows affected";
    }

    // ---- 辅助 ----

    private static List<String> project(List<String> row, MysqlState.Table t, boolean all, List<String> cols) {
        List<String> out = new ArrayList<>();
        if (all) {
            out.addAll(row);
        } else {
            for (String c : cols) {
                int ci = t.getColumns().indexOf(clean(c));
                out.add(ci >= 0 && ci < row.size() ? row.get(ci) : "");
            }
        }
        return out;
    }

    private static boolean matches(List<String> row, MysqlState.Table t, String where) {
        if (where == null) {
            return true;
        }
        return evalConditions(row, t.getColumns(), where);
    }

    private static boolean matchesRow(List<String> row, List<String> cols, String where) {
        if (where == null) {
            return true;
        }
        return evalConditions(row, cols, where);
    }

    private static boolean joinMatch(List<String> lrow, MysqlState.Table lt, List<String> rrow, MysqlState.Table rt, String on) {
        if (on == null) {
            return true;
        }
        int eq = on.indexOf('=');
        if (eq < 0) {
            return false;
        }
        String lc = on.substring(0, eq).trim();
        String rc = on.substring(eq + 1).trim();
        // ON 条件两侧可能带别名限定（p.id=o.patient_id），按实际列名匹配，必要时交换左右
        int li = lt.getColumns().indexOf(bare(lc));
        int ri = rt.getColumns().indexOf(bare(rc));
        if (li < 0 || ri < 0) {
            li = lt.getColumns().indexOf(bare(rc));
            ri = rt.getColumns().indexOf(bare(lc));
        }
        if (li < 0 || ri < 0) {
            return false;
        }
        return lrow.get(li).equals(rrow.get(ri));
    }

    private static boolean evalConditions(List<String> row, List<String> cols, String cond) {
        String[] ands = cond.split("(?i) AND ");
        for (String c : ands) {
            c = c.trim();
            String op = null;
            for (String o : new String[]{"<>", "!=", ">=", "<=", "=", ">", "<"}) {
                int idx = c.indexOf(o);
                if (idx > 0) {
                    op = o;
                    break;
                }
            }
            if (op == null) {
                continue;
            }
            int opIdx = c.indexOf(op);
            String col = bare(c.substring(0, opIdx).trim().replace("`", "").replace("'", "").replace("\"", ""));
            String val = c.substring(opIdx + op.length()).trim().replace("'", "").replace("\"", "");
            int ci = cols.indexOf(col);
            if (ci < 0) {
                for (int i = 0; i < cols.size(); i++) {
                    if (bare(cols.get(i)).equals(col)) {
                        ci = i;
                        break;
                    }
                }
            }
            if (ci < 0) {
                return false;
            }
            String cell = row.get(ci);
            if (!compare(cell, val, op)) {
                return false;
            }
        }
        return true;
    }

    private static boolean compare(String cell, String val, String op) {
        int cmp;
        try {
            cmp = Double.compare(Double.parseDouble(cell), Double.parseDouble(val));
        } catch (NumberFormatException e) {
            cmp = cell.compareTo(val);
        }
        return switch (op) {
            case "=" -> cell.equals(val);
            case "!=", "<>" -> !cell.equals(val);
            case ">" -> cmp > 0;
            case "<" -> cmp < 0;
            case ">=" -> cmp >= 0;
            case "<=" -> cmp <= 0;
            default -> false;
        };
    }

    private static List<String> splitCols(String colsStr) {
        List<String> out = new ArrayList<>();
        for (String c : colsStr.split(",")) {
            out.add(clean(c.trim()));
        }
        return out;
    }

    private static String[] splitClauses(String rest) {
        String from = rest, where = null, order = null, limit = null;
        int wIdx = indexOfWord(rest, "WHERE");
        if (wIdx >= 0) {
            from = rest.substring(0, wIdx).trim();
            rest = rest.substring(wIdx);
        }
        int oIdx = indexOfWord(rest, "ORDER BY");
        if (oIdx >= 0) {
            where = rest.substring(0, oIdx).trim().replaceFirst("(?i)^WHERE\\s+", "");
            rest = rest.substring(oIdx);
        }
        int lIdx = indexOfWord(rest, "LIMIT");
        if (lIdx >= 0) {
            order = rest.substring(0, lIdx).trim().replaceFirst("(?i)^ORDER BY\\s+", "");
            limit = rest.substring(lIdx + "LIMIT".length()).trim();
        } else if (order == null && rest.toUpperCase().startsWith("ORDER BY")) {
            order = rest.replaceFirst("(?i)^ORDER BY\\s+", "");
        }
        if (where == null && wIdx >= 0 && oIdx < 0 && lIdx < 0) {
            where = rest.trim().replaceFirst("(?i)^WHERE\\s+", "");
        }
        if (where == null && rest.toUpperCase().startsWith("WHERE")) {
            where = rest.replaceFirst("(?i)^WHERE\\s+", "");
        }
        return new String[]{from, where, order, limit};
    }

    private static int indexOfWord(String s, String word) {
        int i = s.toUpperCase().indexOf(" " + word + " ");
        return i < 0 ? -1 : i + 1;
    }

    private static String clean(String s) {
        return bare(s.trim().replace("`", "").replace("'", "").replace("\"", ""));
    }

    /** 去掉表别名与列限定符：p.name -> name，patients p -> patients。 */
    private static String bare(String s) {
        String t = s.trim();
        int dot = t.indexOf('.');
        if (dot >= 0) {
            t = t.substring(dot + 1).trim();
        }
        int sp = t.indexOf(' ');
        return sp > 0 ? t.substring(0, sp).trim() : t;
    }

    private static String token(String s, String prefix) {
        String rest = s.substring(prefix.length()).trim();
        int sp = rest.indexOf(' ');
        if (sp < 0) {
            sp = rest.length();
        }
        return rest.substring(0, sp).replace("`", "");
    }

    private static String trunc(String s, int n) {
        return s.length() <= n ? s : s.substring(0, n);
    }
}
