package com.l4d2.modswitcher.core;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 自动定位 Steam 安装的《求生之路2》（app id 550）：
 * 读注册表拿 SteamPath，再解析 libraryfolders.vdf 得到所有库目录，逐个查找。
 */
public final class SteamLocator {

    /** libraryfolders.vdf 里的 "path" "..." 键值对。 */
    private static final Pattern PATH_PATTERN = Pattern.compile("\"path\"\\s*\"([^\"]+)\"");

    private SteamLocator() {
    }

    /** @return L4D2 根目录（含 left4dead2 的那层），找不到返回 null。 */
    public static Path locateGame() {
        for (Path lib : steamLibraryDirs()) {
            Path candidate = lib.resolve("steamapps").resolve("common").resolve("Left 4 Dead 2");
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static List<Path> steamLibraryDirs() {
        Set<Path> dirs = new LinkedHashSet<>();
        Path steamPath = querySteamPath();
        if (steamPath != null) {
            dirs.add(steamPath);
            Path vdf = steamPath.resolve("steamapps").resolve("libraryfolders.vdf");
            if (Files.isRegularFile(vdf)) {
                try {
                    String content = Files.readString(vdf, StandardCharsets.UTF_8);
                    Matcher m = PATH_PATTERN.matcher(content);
                    while (m.find()) {
                        // vdf 里反斜杠被转义为 \\，还原后再当路径。
                        String p = m.group(1).replace("\\\\", "\\");
                        try {
                            Path lib = Path.of(p);
                            if (Files.isDirectory(lib)) {
                                dirs.add(lib);
                            }
                        } catch (Exception ignored) {
                            // 跳过无法解析的路径
                        }
                    }
                } catch (Exception ignored) {
                    // vdf 读取失败则只保留 SteamPath 本身
                }
            }
        }
        return new ArrayList<>(dirs);
    }

    /** 读注册表 HKCU\Software\Valve\Steam 的 SteamPath 值。 */
    private static Path querySteamPath() {
        try {
            Process p = new ProcessBuilder("reg", "query",
                    "HKEY_CURRENT_USER\\Software\\Valve\\Steam", "/v", "SteamPath").start();
            // reg 按系统代码页输出，用默认编码读取以兼容中文路径。
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) {
                    int idx = line.indexOf("REG_SZ");
                    if (idx >= 0) {
                        String value = line.substring(idx + "REG_SZ".length()).trim();
                        if (!value.isBlank()) {
                            return Path.of(value);
                        }
                    }
                }
            }
        } catch (Exception ignored) {
            // 读注册表失败则返回 null
        }
        return null;
    }
}
