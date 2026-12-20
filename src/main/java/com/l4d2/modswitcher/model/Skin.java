package com.l4d2.modswitcher.model;

import java.nio.file.Path;

/**
 * 一个皮肤 mod（单个 .vpk 文件）。分组（category）由它所在的文件夹决定，与文件名无关。
 * enabled 表示是否参与随机（false 则从随机池中剔除）。
 */
public class Skin {
    private final String category;
    private final Path file;
    private boolean enabled;

    public Skin(String category, Path file) {
        this(category, file, true);
    }

    public Skin(String category, Path file, boolean enabled) {
        this.category = category;
        this.file = file;
        this.enabled = enabled;
    }

    public String getCategory() {
        return category;
    }

    public Path getFile() {
        return file;
    }

    public String getFileName() {
        return file.getFileName().toString();
    }

    /** 去掉 .vpk 后缀的显示名。 */
    public String getDisplayName() {
        String name = getFileName();
        return name.toLowerCase().endsWith(".vpk") ? name.substring(0, name.length() - 4) : name;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    public String toString() {
        return getDisplayName();
    }
}
