package com.medops.module.lab.sim;

/**
 * 命令执行结果：标准输出 + 退出码（0 成功，非 0 失败）。
 */
public record CommandResult(String output, int exitCode) {

    public static CommandResult ok(String output) {
        return new CommandResult(output, 0);
    }

    public static CommandResult error(String output) {
        return new CommandResult(output, 1);
    }
}
