package com.medops.module.lab.sim;

import java.util.LinkedHashMap;
import java.util.Map;

/** 虚拟用户管理器：维护虚拟用户列表与当前登录用户。 */
public class VirtualUserManager {

    private Map<String, VirtualUser> users = new LinkedHashMap<>();
    private String currentUser = "medops";

    public VirtualUserManager() {
    }

    public void addUser(VirtualUser u) {
        users.put(u.name(), u);
    }

    public VirtualUser current() {
        return users.get(currentUser);
    }

    public VirtualUser get(String name) {
        return users.get(name);
    }

    public boolean exists(String name) {
        return users.containsKey(name);
    }

    public boolean switchUser(String name) {
        if (users.containsKey(name)) {
            currentUser = name;
            return true;
        }
        return false;
    }

    public String getCurrentUser() { return currentUser; }
    public void setCurrentUser(String currentUser) { this.currentUser = currentUser; }
    public Map<String, VirtualUser> getUsers() { return users; }
    public void setUsers(Map<String, VirtualUser> users) { this.users = users; }
}
