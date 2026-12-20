package com.l4d2.modswitcher.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 应用配置，以 JSON 形式保存在程序目录下（config.json）。
 */
public class AppConfig {

    /** Left 4 Dead 2 根目录（包含 left4dead2.exe 的那一层）。 */
    public String gameDir = "";

    /** 模组目录。为空则默认使用 &lt;程序目录&gt;/模组。 */
    public String poolDir = "";

    /** 界面语言：""=自动，\"zh\"=中文，\"en\"=英文。 */
    public String language = "";

    /** 被禁用的皮肤：key 为幸存者名，value 为该角色下被禁用的文件名列表。默认全部启用。 */
    public Map<String, List<String>> disabledSkins = new HashMap<>();

    public static AppConfig load(Path file) {
        AppConfig config = new AppConfig();
        if (Files.exists(file)) {
            try {
                String json = Files.readString(file, StandardCharsets.UTF_8);
                AppConfig parsed = new Gson().fromJson(json, AppConfig.class);
                if (parsed != null) {
                    config = parsed;
                }
            } catch (Exception e) {
                // 解析失败则退回默认配置
            }
        }
        config.normalize();
        return config;
    }

    public void save(Path file) throws IOException {
        normalize();
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        Files.writeString(file, gson.toJson(this), StandardCharsets.UTF_8);
    }

    public boolean isDisabled(String survivorName, String fileName) {
        List<String> list = disabledSkins.get(survivorName);
        return list != null && list.contains(fileName);
    }

    public void setDisabled(String survivorName, String fileName, boolean disabled) {
        if (disabled) {
            List<String> list = disabledSkins.computeIfAbsent(survivorName, k -> new ArrayList<>());
            if (!list.contains(fileName)) {
                list.add(fileName);
            }
        } else {
            List<String> list = disabledSkins.get(survivorName);
            if (list != null) {
                list.remove(fileName);
                if (list.isEmpty()) {
                    disabledSkins.remove(survivorName);
                }
            }
        }
    }

    /** 清理 disabledSkins 中已不存在的皮肤（existing 为 "category\0fileName" 集合）。 */
    public void pruneDisabled(Set<String> existing) {
        disabledSkins.entrySet().removeIf(e -> {
            e.getValue().removeIf(fileName -> !existing.contains(e.getKey() + '\0' + fileName));
            return e.getValue().isEmpty();
        });
    }

    private void normalize() {
        if (disabledSkins == null) {
            disabledSkins = new HashMap<>();
        }
    }
}
