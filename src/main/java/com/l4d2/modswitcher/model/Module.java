package com.l4d2.modswitcher.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 随机池中的一个模块（一个文件夹）。可以同时是叶子（直接含 .vpk 皮肤）和父节点（含子模块）。
 * path 为相对池根目录的路径，用 "/" 分隔；根节点 path 为空字符串。
 */
public class Module {
    private final String name;
    private final String path;
    private final List<Module> children = new ArrayList<>();
    private final List<Skin> skins = new ArrayList<>();

    public Module(String name, String path) {
        this.name = name;
        this.path = path;
    }

    public String getName() {
        return name;
    }

    public String getPath() {
        return path;
    }

    public List<Module> getChildren() {
        return children;
    }

    public List<Skin> getSkins() {
        return skins;
    }

    public boolean hasSkins() {
        return !skins.isEmpty();
    }

    /** 显示名即原始文件夹名（不做翻译，文件夹叫什么 GUI 就显示什么）。 */
    @Override
    public String toString() {
        return name;
    }
}
