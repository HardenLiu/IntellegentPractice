package com.medops.module.lab.sim;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 虚拟文件系统节点（文件或目录）。
 * 权限用三位八进制数表示（如 644、755）。
 */
public class VfsNode {

    private String name;
    private final boolean directory;
    private String content;
    private final String owner;
    private final String group;
    private int mode;
    private final Map<String, VfsNode> children;
    private LocalDateTime modifiedAt;

    public VfsNode(String name, boolean directory, String owner, String group, int mode) {
        this.name = name;
        this.directory = directory;
        this.owner = owner;
        this.group = group;
        this.mode = mode;
        this.content = "";
        this.children = directory ? new LinkedHashMap<>() : Map.of();
        this.modifiedAt = LocalDateTime.now();
    }

    public static VfsNode dir(String name, int mode) {
        return new VfsNode(name, true, "root", "root", mode);
    }

    public static VfsNode file(String name, String content, int mode) {
        VfsNode node = new VfsNode(name, false, "root", "root", mode);
        node.setContent(content);
        return node;
    }

    public void addChild(VfsNode child) {
        if (directory) {
            children.put(child.getName(), child);
        }
    }

    public VfsNode getChild(String name) {
        return children.get(name);
    }

    /**
     * 将八进制权限渲染为 ls -l 样式（如 -rw-r--r--）。
     */
    public String permissionString() {
        StringBuilder sb = new StringBuilder(10);
        sb.append(directory ? 'd' : '-');
        sb.append(rwx((mode >> 6) & 7));
        sb.append(rwx((mode >> 3) & 7));
        sb.append(rwx(mode & 7));
        return sb.toString();
    }

    private String rwx(int bits) {
        return new String(new char[]{
                (bits & 4) != 0 ? 'r' : '-',
                (bits & 2) != 0 ? 'w' : '-',
                (bits & 1) != 0 ? 'x' : '-'
        });
    }

    public String getName() {
        return name;
    }

    public void rename(String newName) {
        this.name = newName;
    }

    public boolean isDirectory() {
        return directory;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
        this.modifiedAt = LocalDateTime.now();
    }

    public String getOwner() {
        return owner;
    }

    public String getGroup() {
        return group;
    }

    public int getMode() {
        return mode;
    }

    public void setMode(int mode) {
        this.mode = mode;
    }

    public Map<String, VfsNode> getChildren() {
        return children;
    }

    public LocalDateTime getModifiedAt() {
        return modifiedAt;
    }

    public void touch() {
        this.modifiedAt = LocalDateTime.now();
    }
}
