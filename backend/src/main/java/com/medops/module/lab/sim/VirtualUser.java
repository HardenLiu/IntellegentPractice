package com.medops.module.lab.sim;

import java.util.List;

/** 虚拟系统用户。 */
public record VirtualUser(String name, int uid, int gid, String home, List<String> groups, boolean sudoer) {
    public boolean inGroup(String group) {
        return groups != null && groups.contains(group);
    }
}
