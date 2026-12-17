package com.medops.module.lab.sim;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 虚拟文件系统节点（文件/目录）。
 * 显式 getter/setter + 无参构造，确保 Jackson 可完整序列化/反序列化（用于快照与会话持久化）。
 * 权限 mode 为三位八进制（如 0644、0755）。
 */
public class VfsNode {

    private String name;
    private boolean directory;
    private String content;
    private String owner;
    private String group;
    private int mode;
    private Map<String, VfsNode> children = new LinkedHashMap<>();
    private LocalDateTime modifiedAt;
    private long declaredSize;

    public VfsNode() {
    }

    public static VfsNode dir(String name, int mode) {
        return dir(name, "root", "root", mode);
    }

    public static VfsNode dir(String name, String owner, String group, int mode) {
        VfsNode n = new VfsNode();
        n.name = name;
        n.directory = true;
        n.owner = owner;
        n.group = group;
        n.mode = mode;
        n.children = new LinkedHashMap<>();
        n.modifiedAt = LocalDateTime.now();
        return n;
    }

    public static VfsNode file(String name, String content, int mode) {
        return file(name, content, "root", "root", mode);
    }

    public static VfsNode file(String name, String content, String owner, String group, int mode) {
        VfsNode n = new VfsNode();
        n.name = name;
        n.directory = false;
        n.content = content;
        n.owner = owner;
        n.group = group;
        n.mode = mode;
        n.children = new LinkedHashMap<>();
        n.modifiedAt = LocalDateTime.now();
        return n;
    }

    public boolean isDirectory() {
        return directory;
    }

    public void addChild(VfsNode child) {
        children.put(child.getName(), child);
    }

    public VfsNode child(String name) {
        return children.get(name);
    }

    public void removeChild(String name) {
        children.remove(name);
    }

    /** 文件字节数（目录为 0），参与磁盘使用量计算；大文件可用 declaredSize 模拟占用。 */
    public long size() {
        if (directory) {
            return 0;
        }
        if (declaredSize > 0) {
            return declaredSize;
        }
        return content == null ? 0 : content.getBytes(StandardCharsets.UTF_8).length;
    }

    /** 如 -rw-r--r-- 或 drwxr-xr-x。 */
    public String permissionString() {
        char type = directory ? 'd' : '-';
        return type + rwx((mode >> 6) & 7) + rwx((mode >> 3) & 7) + rwx(mode & 7);
    }

    public String modeOctal() {
        return String.format("%o", mode);
    }

    private static String rwx(int bits) {
        return ((bits & 4) != 0 ? "r" : "-") + ((bits & 2) != 0 ? "w" : "-") + ((bits & 1) != 0 ? "x" : "-");
    }

    // ---- getters / setters ----

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public boolean isDir() { return directory; }
    public void setDirectory(boolean directory) { this.directory = directory; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; this.modifiedAt = LocalDateTime.now(); }

    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }

    public String getGroup() { return group; }
    public void setGroup(String group) { this.group = group; }

    public int getMode() { return mode; }
    public void setMode(int mode) { this.mode = mode; }

    public Map<String, VfsNode> getChildren() { return children; }
    public void setChildren(Map<String, VfsNode> children) { this.children = children; }

    public LocalDateTime getModifiedAt() { return modifiedAt; }
    public void setModifiedAt(LocalDateTime modifiedAt) { this.modifiedAt = modifiedAt; }

    public long getDeclaredSize() { return declaredSize; }
    public void setDeclaredSize(long declaredSize) { this.declaredSize = declaredSize; }
}
