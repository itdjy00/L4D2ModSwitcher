package com.l4d2.modswitcher;

import com.formdev.flatlaf.FlatLightLaf;
import com.l4d2.modswitcher.config.AppConfig;
import com.l4d2.modswitcher.core.AppPaths;
import com.l4d2.modswitcher.core.GameLauncher;
import com.l4d2.modswitcher.core.I18n;
import com.l4d2.modswitcher.core.SkinPoolScanner;
import com.l4d2.modswitcher.core.SkinSwitcher;
import com.l4d2.modswitcher.gui.MainFrame;
import com.l4d2.modswitcher.model.Module;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

/**
 * 程序入口。根据是否带参数分流：
 * <ul>
 *   <li>带参数（Steam 的 %command% 展开成游戏命令行）→ 自动模式：随机切换皮肤并启动游戏</li>
 *   <li>不带参数（直接双击）→ 图形界面：管理随机池</li>
 * </ul>
 */
public class Main {

    public static void main(String[] args) {
        if (args.length > 0) {
            runAutoMode(args);
        } else {
            runGuiMode();
        }
    }

    /** 自动模式：args 就是 Steam 传入的游戏启动命令（%command%）。 */
    private static void runAutoMode(String[] gameCommand) {
        try {
            AppConfig config = AppConfig.load(AppPaths.configFile());
            I18n.init(config.language);
            Path poolDir = resolvePoolDir(config);

            SkinPoolScanner.ensureFolders(poolDir);
            Module root = SkinPoolScanner.scan(poolDir, config);

            // 游戏根目录优先从 %command% 里的 exe 路径推导，失败再退回配置。
            Path gameDir = deriveGameDir(gameCommand, config);

            int switched = new SkinSwitcher(gameDir).switchSkins(root, new Random());

            // 启动游戏并阻塞等待，直到游戏退出，保证 Steam 的"运行中"状态与游戏一致。
            int exitCode = GameLauncher.launchAndWait(gameCommand);
            System.exit(exitCode);
        } catch (Exception e) {
            showErrorAndExit(I18n.t("error.switchFailedTitle"), e);
        }
    }

    private static void runGuiMode() {
        SwingUtilities.invokeLater(() -> {
            try {
                FlatLightLaf.setup();
                new MainFrame().setVisible(true);
            } catch (Throwable e) {
                showErrorAndExit(I18n.t("error.guiFailedTitle"), e);
            }
        });
    }

    private static Path resolvePoolDir(AppConfig config) {
        return (config.poolDir == null || config.poolDir.isBlank())
                ? AppPaths.defaultPoolDir()
                : Path.of(config.poolDir);
    }

    private static Path deriveGameDir(String[] gameCommand, AppConfig config) {
        try {
            Path exe = Path.of(gameCommand[0]).toAbsolutePath();
            Path parent = exe.getParent(); // exe 位于 Left 4 Dead 2/ 根目录
            if (parent != null && Files.isDirectory(parent.resolve("left4dead2"))) {
                return parent;
            }
        } catch (Exception ignored) {
            // fall through
        }
        if (config.gameDir != null && !config.gameDir.isBlank()) {
            return Path.of(config.gameDir);
        }
        throw new IllegalStateException(I18n.t("error.noGameDir"));
    }

    private static void showErrorAndExit(String title, Throwable e) {
        e.printStackTrace();
        String detail = e.getMessage() == null ? e.toString() : e.getMessage();
        JOptionPane.showMessageDialog(null, title + I18n.t("error.separator") + detail,
                I18n.t("dialog.error"), JOptionPane.ERROR_MESSAGE);
        System.exit(1);
    }
}
