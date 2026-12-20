package com.l4d2.modswitcher.core;

import com.l4d2.modswitcher.model.Module;
import com.l4d2.modswitcher.model.Skin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

/**
 * 执行随机切换：递归遍历模块树，为每个含皮肤的模块随机挑一个皮肤，复制进游戏的 addons 目录，
 * 并统一加前缀以便区分"本工具放置的"和"用户自己放的其他 mod"。
 */
public final class SkinSwitcher {

    /** 本工具复制进 addons 的文件统一前缀。 */
    public static final String PREFIX = "_switcher_";

    private final Path addonsDir;

    public SkinSwitcher(Path gameDir) {
        this.addonsDir = gameDir.resolve("left4dead2").resolve("addons");
    }

    public Path getAddonsDir() {
        return addonsDir;
    }

    /**
     * 随机切换皮肤。
     *
     * @return 成功切换的模块数量
     */
    public int switchSkins(Module root, Random random) throws IOException {
        cleanManaged();
        int[] switched = {0};
        switchRecursive(root, random, switched);
        return switched[0];
    }

    private void switchRecursive(Module module, Random random, int[] switched) throws IOException {
        List<Skin> candidates = module.getSkins().stream().filter(Skin::isEnabled).toList();
        if (!candidates.isEmpty()) {
            Skin chosen = candidates.get(random.nextInt(candidates.size()));
            // 前缀带模块路径，避免不同模块下的同名文件在 addons 里互相覆盖。
            String seg = module.getPath().replace('/', '_');
            Path target = addonsDir.resolve(PREFIX + (seg.isEmpty() ? "" : seg + "_") + chosen.getFileName());
            Files.copy(chosen.getFile(), target, StandardCopyOption.REPLACE_EXISTING);
            switched[0]++;
        }
        for (Module child : module.getChildren()) {
            switchRecursive(child, random, switched);
        }
    }

    /** 删除所有本工具之前放置的文件。 */
    public void cleanManaged() throws IOException {
        if (!Files.isDirectory(addonsDir)) {
            return;
        }
        try (Stream<Path> entries = Files.list(addonsDir)) {
            for (Path p : entries.filter(f -> f.getFileName().toString().startsWith(PREFIX)).toList()) {
                Files.deleteIfExists(p);
            }
        }
    }
}
