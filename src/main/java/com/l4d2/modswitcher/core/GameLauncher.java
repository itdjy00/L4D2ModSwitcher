package com.l4d2.modswitcher.core;

/**
 * 用 Steam 传入的原始命令行（%command%）启动游戏并等待其退出。
 */
public final class GameLauncher {

    private GameLauncher() {
    }

    public static int launchAndWait(String[] command) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.inheritIO();
        Process process = pb.start();
        return process.waitFor();
    }
}
