package com.medops.module.lab.sim;

import java.util.ArrayList;
import java.util.List;

/**
 * 命令解析器：独立实现分词（支持单/双引号）、管道（|）与重定向（>、>>）。
 * 不调用真实 Shell，不依赖字符串简单分割。
 */
public final class LinuxCommandParser {

    private LinuxCommandParser() {
    }

    /** 管道中的一个命令段。 */
    public static final class Segment {
        private final List<String> argv;
        private final String redirectOp;   // null / ">" / ">>"
        private final String redirectTarget;

        Segment(List<String> argv, String redirectOp, String redirectTarget) {
            this.argv = argv;
            this.redirectOp = redirectOp;
            this.redirectTarget = redirectTarget;
        }

        public List<String> getArgv() { return argv; }
        public String getRedirectOp() { return redirectOp; }
        public String getRedirectTarget() { return redirectTarget; }
    }

    /** 一整条命令行（可能包含多个管道段）。 */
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
        for (int i = 0; i < tokens.size(); i++) {
            String tok = tokens.get(i);
            if ("|".equals(tok)) {
                segments.add(new Segment(new ArrayList<>(current), redirectOp, redirectTarget));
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
        segments.add(new Segment(new ArrayList<>(current), redirectOp, redirectTarget));
        return new ParsedLine(segments);
    }

    /** 分词：按空白切分，| 与 > 作为独立符号，单双引号内整体保留。 */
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
