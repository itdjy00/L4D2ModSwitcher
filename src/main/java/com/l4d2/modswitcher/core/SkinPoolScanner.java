package com.l4d2.modswitcher.core;

import com.l4d2.modswitcher.config.AppConfig;
import com.l4d2.modswitcher.model.Categories;
import com.l4d2.modswitcher.model.Module;
import com.l4d2.modswitcher.model.Skin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * 扫描模组目录，递归构建模块树：每个含 .vpk 的文件夹是一个随机槽位（叶子），
 * 含子文件夹则递归为父模块。皮肤归属只认文件夹，不解析文件名。
 */
public final class SkinPoolScanner {

    private SkinPoolScanner() {
    }

    /** 扫描整个池，返回根模块（根只作容器，不含皮肤）。扫描后会顺带清理配置里已失效的禁用项。 */
    public static Module scan(Path poolDir, AppConfig config) throws IOException {
        Module root = new Module(poolDir.getFileName().toString(), "");
        Set<String> existing = new HashSet<>();
        if (Files.isDirectory(poolDir)) {
            scanChildren(poolDir, "", root, config, existing);
            config.pruneDisabled(existing);
        }
        return root;
    }

    private static void scanChildren(Path dir, String basePath, Module parent, AppConfig config, Set<String> existing) throws IOException {
        for (Path sub : listSubdirsSorted(dir, basePath)) {
            String name = sub.getFileName().toString();
            String path = basePath.isEmpty() ? name : basePath + "/" + name;
            Module module = new Module(name, path);
            scanSkins(sub, name, config, module.getSkins(), existing);
            scanChildren(sub, path, module, config, existing);
            parent.getChildren().add(module);
        }
    }

    private static void scanSkins(Path folder, String category, AppConfig config, List<Skin> out, Set<String> existing) throws IOException {
        try (Stream<Path> entries = Files.list(folder)) {
            entries.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".vpk"))
                    .sorted()
                    .forEach(p -> {
                        String fileName = p.getFileName().toString();
                        out.add(new Skin(category, p, !config.isDisabled(category, fileName)));
                        existing.add(category + '\0' + fileName);
                    });
        }
    }

    /** 列出子文件夹，按默认顺序（Categories.DEFAULT_FOLDERS）优先，其余按字母序。 */
    private static List<Path> listSubdirsSorted(Path dir, String basePath) throws IOException {
        List<Path> dirs = new ArrayList<>();
        try (Stream<Path> entries = Files.list(dir)) {
            dirs = new ArrayList<>(entries.filter(Files::isDirectory).toList());
        }
        dirs.sort(Comparator
                .comparingInt((Path p) -> {
                    String name = p.getFileName().toString();
                    String rel = basePath.isEmpty() ? name : basePath + "/" + name;
                    int idx = Categories.DEFAULT_FOLDERS.indexOf(rel);
                    return idx >= 0 ? idx : Integer.MAX_VALUE;
                })
                .thenComparing(p -> p.getFileName().toString()));
        return dirs;
    }

    /** 确保模组目录和默认模块子文件夹存在。 */
    public static void ensureFolders(Path poolDir) throws IOException {
        Files.createDirectories(poolDir);
        for (String rel : Categories.DEFAULT_FOLDERS) {
            Files.createDirectories(poolDir.resolve(rel));
        }
    }
}
