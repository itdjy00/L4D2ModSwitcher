package com.l4d2.modswitcher.core;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 统一解析程序用到的目录，全部锚定在程序自身所在目录。
 */
public final class AppPaths {

    private AppPaths() {
    }

    /** 程序所在目录（exe/jar 的父目录；在 IDE 里运行时退回工作目录）。 */
    public static Path programDir() {
        try {
            Path loc = Path.of(AppPaths.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path dir = Files.isRegularFile(loc) ? loc.getParent() : loc;
            // jpackage app-image：jar 位于 app/ 子目录，exe 与 runtime/ 在其父目录。
            if (dir != null && dir.getParent() != null
                    && Files.isDirectory(dir.getParent().resolve("runtime"))) {
                return dir.getParent();
            }
            if (dir != null) {
                return dir;
            }
        } catch (Exception ignored) {
            // fall through
        }
        return Path.of(System.getProperty("user.dir"));
    }

    /** 数据目录（config.json 与默认模组池）。程序目录可写则就地存放（便携），否则回退到 %APPDATA%。 */
    public static Path dataDir() {
        Path prog = programDir();
        if (isWritable(prog)) {
            return prog;
        }
        String appData = System.getenv("APPDATA");
        Path fallback = (appData == null || appData.isBlank()
                ? Path.of(System.getProperty("user.home"))
                : Path.of(appData)).resolve("L4D2ModSwitcher");
        try {
            Files.createDirectories(fallback);
        } catch (Exception ignored) {
            // 仍返回该路径，由调用方处理后续失败
        }
        return fallback;
    }

    public static Path configFile() {
        return dataDir().resolve("config.json");
    }

    public static Path defaultPoolDir() {
        return dataDir().resolve("mods");
    }

    private static boolean isWritable(Path dir) {
        try {
            Files.createDirectories(dir);
            Path probe = Files.createTempFile(dir, ".writetest", null);
            Files.deleteIfExists(probe);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
