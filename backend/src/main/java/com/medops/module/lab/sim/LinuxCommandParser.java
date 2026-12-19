package com.medops.module.lab.sim;

import java.util.ArrayList;
import java.util.List;

/**
 * 命令解析器：独立实现分词（支持单/双引号）、管道（|）、顺序执行（&&、;）与重定向（>、>>）。
 * 不调用真实 Shell，不依赖字符串简单分割。
 */
public final class LinuxCommandParser {

    private LinuxCommandParser() {
    }

    /** 命令段与后一段的连接方式。 */
    public enum Chain {
        /** 管道：后一段读取前一段的标准输出。 */
        PIPE,
        /** 前一段成功才执行后一段。 */
        AND,
        /** 无论前一段结果如何都执行后一段。 */
        SEQ
    }

    /** 一条命令行中的一个命令段。 */
    public static final class Segment {
        private final List<String> argv;
        private final String redirectOp;   // null / ">" / ">>"
        private final String redirectTarget;
        private final Chain next;          // 与后一段的连接方式

        Segment(List<String> argv, String redirectOp, String redirectTarget, Chain next) {
            this.argv = argv;
            this.redirectOp = redirectOp;
            this.redirectTarget = redirectTarget;
            this.next = next;
        }

        public List<String> getArgv() { return argv; }
        public String getRedirectOp() { return redirectOp; }
        public String getRedirectTarget() { return redirectTarget; }
        public Chain getNext() { return next; }
    }

    /** 一整条命令行（可能包含多个命令段）。 */
    public static final class ParsedLine {
        private final List<Segment> segments;

        ParsedLine(List<Segment> segments) {
            this.segments = segments;
        }

        public List<Segment> getSegments() { return segments; }
    }

    public static ParsedLine parse(String line) {
        List<String> tokens = tokenize(line);
        List<Segment> segments = new ArrayList<>();
        List<String> current = new ArrayList<>();
        String redirectOp = null;
        String redirectTarget = null;
        for (String tok : tokens) {
            Chain chain = chainOf(tok);
            if (chain != null) {
                segments.add(new Segment(new ArrayList<>(current), redirectOp, redirectTarget, chain));
                current.clear();
                redirectOp = null;
                redirectTarget = null;
            } else if (">".equals(tok) || ">>".equals(tok)) {
                redirectOp = tok;
                redirectTarget = null;
            } else if (redirectOp != null && redirectTarget == null) {
                redirectTarget = tok;
            } else {
                current.add(tok);
            }
        }
        segments.add(new Segment(new ArrayList<>(current), redirectOp, redirectTarget, Chain.SEQ));
        return new ParsedLine(segments);
    }

    private static Chain chainOf(String token) {
        if ("|".equals(token)) {
            return Chain.PIPE;
        }
        if ("&&".equals(token)) {
            return Chain.AND;
        }
        if (";".equals(token) || "&".equals(token)) {
            return Chain.SEQ;
        }
        return null;
    }

    /** 分词：按空白切分，|、>、&、; 作为独立符号，单双引号内整体保留。 */
    public static List<String> tokenize(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        char quote = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quote != 0) {
                if (c == quote) {
                    quote = 0;
                } else {
                    cur.append(c);
                }
            } else if (c == '\'' || c == '"') {
                quote = c;
            } else if (c == '|') {
                flush(tokens, cur);
                tokens.add("|");
            } else if (c == ';') {
                flush(tokens, cur);
                tokens.add(";");
            } else if (c == '&') {
                flush(tokens, cur);
                if (i + 1 < line.length() && line.charAt(i + 1) == '&') {
                    tokens.add("&&");
                    i++;
                } else {
                    tokens.add("&");
                }
            } else if (c == '>') {
                flush(tokens, cur);
                if (i + 1 < line.length() && line.charAt(i + 1) == '>') {
                    tokens.add(">>");
                    i++;
                } else {
                    tokens.add(">");
                }
            } else if (Character.isWhitespace(c)) {
                flush(tokens, cur);
            } else {
                cur.append(c);
            }
        }
        flush(tokens, cur);
        return tokens;
    }

    private static void flush(List<String> tokens, StringBuilder cur) {
        if (cur.length() > 0) {
            tokens.add(cur.toString());
            cur.setLength(0);
        }
    }
}
