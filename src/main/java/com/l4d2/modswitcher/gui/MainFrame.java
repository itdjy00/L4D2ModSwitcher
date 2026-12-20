package com.l4d2.modswitcher.gui;

import com.l4d2.modswitcher.config.AppConfig;
import com.l4d2.modswitcher.core.AppPaths;
import com.l4d2.modswitcher.core.I18n;
import com.l4d2.modswitcher.core.SkinPoolScanner;
import com.l4d2.modswitcher.core.SkinSwitcher;
import com.l4d2.modswitcher.core.SteamLocator;
import com.l4d2.modswitcher.model.Module;
import com.l4d2.modswitcher.model.Skin;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.ListSelectionModel;
import javax.swing.event.TableModelEvent;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;
import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

/**
 * 图形界面：以树形管理随机池（每个模块=一个文件夹，含 .vpk 的模块是随机槽位），
 * 支持模块增删改、皮肤增删改（批量）、启用开关、设置游戏目录、中英切换。
 */
public class MainFrame extends JFrame {

    private final AppConfig config;
    private final Path poolDir;
    private Module root;

    private final JTree moduleTree = new JTree();
    private final DefaultTableModel skinTableModel = new DefaultTableModel() {
        @Override
        public boolean isCellEditable(int row, int column) {
            return column == 0; // 只有复选框列可编辑
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            return columnIndex == 0 ? Boolean.class : String.class;
        }
    };
    private final JTable skinTable = new JTable(skinTableModel);
    private List<Skin> currentSkins = new ArrayList<>();

    private final JTextField gameDirField = new JTextField();
    private final JLabel statusLabel = new JLabel();

    public MainFrame() throws IOException {
        this.config = AppConfig.load(AppPaths.configFile());
        I18n.init(config.language);
        if (config.gameDir == null || config.gameDir.isBlank()) {
            Path detected = SteamLocator.locateGame();
            if (detected != null) {
                config.gameDir = detected.toString();
            }
        }
        this.poolDir = resolvePoolDir();
        SkinPoolScanner.ensureFolders(poolDir);
        this.root = new Module(poolDir.getFileName().toString(), "");

        setTitle("L4D2ModSwitcher");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(840, 580);
        setLocationRelativeTo(null);

        initComponents();
        refreshPool();

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                saveConfig();
            }
        });
    }

    private Path resolvePoolDir() {
        return (config.poolDir == null || config.poolDir.isBlank())
                ? AppPaths.defaultPoolDir()
                : Path.of(config.poolDir);
    }

    // ---------- UI 布局 ----------

    private void initComponents() {
        setLayout(new BorderLayout(8, 8));

        // 顶部：游戏目录（输入框 + 浏览）在左，语言切换在右
        JPanel top = new JPanel(new BorderLayout(6, 6));
        top.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel gamePanel = new JPanel(new BorderLayout(6, 0));
        gamePanel.add(new JLabel(I18n.t("top.gameDir")), BorderLayout.WEST);
        gameDirField.setText(config.gameDir);
        gamePanel.add(gameDirField, BorderLayout.CENTER);
        JButton browseGame = new JButton(I18n.t("btn.browse"));
        browseGame.addActionListener(e -> browseGameDir());
        gamePanel.add(browseGame, BorderLayout.EAST);
        top.add(gamePanel, BorderLayout.CENTER);

        JPanel langPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        langPanel.add(new JLabel(I18n.t("top.language")));
        JComboBox<String> langCombo = new JComboBox<>(new String[]{"中文", "English"});
        langCombo.setSelectedItem(I18n.isZh() ? "中文" : "English");
        langCombo.addActionListener(e -> changeLanguage((String) langCombo.getSelectedItem()));
        langPanel.add(langCombo);
        top.add(langPanel, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        // 左侧：模块树 + 模块操作按钮
        moduleTree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        moduleTree.setRootVisible(true);
        moduleTree.setRowHeight(24);
        moduleTree.setShowsRootHandles(true);
        moduleTree.addTreeSelectionListener(e -> updateSkinList());

        JButton addModuleBtn = new JButton(I18n.t("btn.addModule"));
        JButton renameModuleBtn = new JButton(I18n.t("btn.renameModule"));
        JButton deleteModuleBtn = new JButton(I18n.t("btn.deleteModule"));
        addModuleBtn.addActionListener(e -> addModule());
        renameModuleBtn.addActionListener(e -> renameModule());
        deleteModuleBtn.addActionListener(e -> deleteModule());

        JPanel moduleBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 4));
        moduleBar.add(addModuleBtn);
        moduleBar.add(renameModuleBtn);
        moduleBar.add(deleteModuleBtn);

        JScrollPane leftTree = new JScrollPane(moduleTree);
        JPanel left = new JPanel(new BorderLayout(0, 4));
        left.setBorder(BorderFactory.createTitledBorder(I18n.t("panel.modules")));
        left.add(moduleBar, BorderLayout.NORTH);
        left.add(leftTree, BorderLayout.CENTER);

        // 右侧：顶部「随机启用」 + 该模块的皮肤表格
        JPanel skinBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        JButton randomEnableBtn = new JButton(I18n.t("btn.randomEnable"));
        randomEnableBtn.addActionListener(e -> randomEnable());
        skinBar.add(randomEnableBtn);

        skinTableModel.setColumnIdentifiers(new Object[]{I18n.t("col.enabled"), I18n.t("col.fileName")});
        skinTable.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        skinTable.setRowHeight(26);
        skinTable.setRowSelectionAllowed(true);
        skinTable.setColumnSelectionAllowed(false);
        skinTable.setFillsViewportHeight(true);
        skinTable.getColumnModel().getColumn(0).setMaxWidth(70);
        skinTable.getColumnModel().getColumn(0).setPreferredWidth(70);
        skinTableModel.addTableModelListener(this::onSkinChecked);

        // 点击「启用」表头：全部启用/禁用（toggle）
        skinTable.getTableHeader().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (skinTable.columnAtPoint(e.getPoint()) == 0) {
                    toggleAllEnabled();
                }
            }
        });

        JScrollPane right = new JScrollPane(skinTable);
        right.setBorder(BorderFactory.createTitledBorder(I18n.t("panel.skins")));

        JPanel rightPanel = new JPanel(new BorderLayout(0, 4));
        rightPanel.add(skinBar, BorderLayout.NORTH);
        rightPanel.add(right, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, rightPanel);
        split.setResizeWeight(0.34);
        add(split, BorderLayout.CENTER);

        // 底部：皮肤操作按钮 + 状态
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        JButton addBtn = new JButton(I18n.t("btn.addSkins"));
        JButton delBtn = new JButton(I18n.t("btn.deleteSkins"));
        JButton renBtn = new JButton(I18n.t("btn.renameSkin"));
        JButton moveBtn = new JButton(I18n.t("btn.moveSkins"));
        JButton scanBtn = new JButton(I18n.t("btn.rescan"));
        JButton openBtn = new JButton(I18n.t("btn.openPool"));
        JButton switchBtn = new JButton(I18n.t("btn.randomSwitch"));

        addBtn.addActionListener(e -> addSkin());
        delBtn.addActionListener(e -> deleteSkin());
        renBtn.addActionListener(e -> renameSkin());
        moveBtn.addActionListener(e -> moveSkin());
        scanBtn.addActionListener(e -> refreshPool());
        openBtn.addActionListener(e -> openPoolFolder());
        switchBtn.addActionListener(e -> randomSwitchNow());

        buttons.add(addBtn);
        buttons.add(delBtn);
        buttons.add(renBtn);
        buttons.add(moveBtn);
        buttons.add(scanBtn);
        buttons.add(openBtn);
        buttons.add(switchBtn);

        JPanel south = new JPanel(new BorderLayout());
        south.add(buttons, BorderLayout.CENTER);
        south.add(statusLabel, BorderLayout.SOUTH);
        add(south, BorderLayout.SOUTH);

        statusLabel.setText(I18n.t("status.ready"));
    }

    /** 切换界面语言：保存后重建窗口，让所有文案/树重新按新语言渲染。 */
    private void changeLanguage(String lang) {
        String code = "English".equals(lang) ? "en" : "zh";
        if ("zh".equals(code) == I18n.isZh()) {
            return; // 语言没变，避免无谓重建
        }
        config.language = code;
        saveConfig();
        setVisible(false);
        dispose();
        try {
            new MainFrame().setVisible(true);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(null,
                    I18n.t("error.guiFailedTitle") + I18n.t("error.separator") + ex.getMessage(),
                    I18n.t("dialog.error"), JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
    }

    // ---------- 模块树 ----------

    private DefaultMutableTreeNode buildTreeNode(Module module) {
        DefaultMutableTreeNode node = new DefaultMutableTreeNode(module);
        for (Module child : module.getChildren()) {
            node.add(buildTreeNode(child));
        }
        return node;
    }

    private void rebuildTree() {
        moduleTree.setModel(new DefaultTreeModel(buildTreeNode(root)));
        for (int i = 0; i < moduleTree.getRowCount(); i++) {
            moduleTree.expandRow(i);
        }
    }

    private Module selectedModule() {
        DefaultMutableTreeNode node = (DefaultMutableTreeNode) moduleTree.getLastSelectedPathComponent();
        return node == null ? null : (Module) node.getUserObject();
    }

    private void selectModuleByPath(String path) {
        DefaultMutableTreeNode rootNode = (DefaultMutableTreeNode) moduleTree.getModel().getRoot();
        if (rootNode == null) {
            return;
        }
        DefaultMutableTreeNode found = findNode(rootNode, path);
        if (found != null) {
            TreePath tp = new TreePath(found.getPath());
            moduleTree.setSelectionPath(tp);
            moduleTree.scrollPathToVisible(tp);
        }
    }

    private DefaultMutableTreeNode findNode(DefaultMutableTreeNode node, String path) {
        if (((Module) node.getUserObject()).getPath().equals(path)) {
            return node;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            DefaultMutableTreeNode r = findNode((DefaultMutableTreeNode) node.getChildAt(i), path);
            if (r != null) {
                return r;
            }
        }
        return null;
    }

    private List<Module> flatten() {
        List<Module> out = new ArrayList<>();
        for (Module child : root.getChildren()) {
            out.add(child);
            out.addAll(flatten(child));
        }
        return out;
    }

    private List<Module> flatten(Module module) {
        List<Module> out = new ArrayList<>();
        for (Module child : module.getChildren()) {
            out.add(child);
            out.addAll(flatten(child));
        }
        return out;
    }

    // ---------- 模块增删改 ----------

    private void addModule() {
        Module parent = selectedModule();
        String parentPath = parent == null ? "" : parent.getPath();
        String parentName = parent == null
                ? poolDir.getFileName().toString()
                : parent.getName();
        String name = (String) JOptionPane.showInputDialog(this,
                I18n.t("dialog.addModule.message", parentName),
                I18n.t("dialog.addModule.title"), JOptionPane.PLAIN_MESSAGE);
        if (name == null || name.isBlank()) {
            return;
        }
        name = name.trim();
        if (name.contains("/") || name.contains("\\")) {
            JOptionPane.showMessageDialog(this, I18n.t("dialog.nameNoSlash"));
            return;
        }
        Path newDir = poolDir.resolve(parentPath.isEmpty() ? name : parentPath + "/" + name);
        try {
            if (Files.exists(newDir)) {
                JOptionPane.showMessageDialog(this, I18n.t("dialog.moduleExists"));
                return;
            }
            Files.createDirectories(newDir);
            String newPath = parentPath.isEmpty() ? name : parentPath + "/" + name;
            refreshPool();
            selectModuleByPath(newPath);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, I18n.t("dialog.createFailed", ex.getMessage()),
                    I18n.t("dialog.error"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void renameModule() {
        Module module = selectedModule();
        if (module == null) {
            JOptionPane.showMessageDialog(this, I18n.t("msg.selectModule"));
            return;
        }
        if (module.getPath().isEmpty()) {
            JOptionPane.showMessageDialog(this, I18n.t("msg.rootNoRename"));
            return;
        }
        String newName = (String) JOptionPane.showInputDialog(this, I18n.t("dialog.renameModule.message"),
                I18n.t("dialog.renameModule.title"), JOptionPane.PLAIN_MESSAGE, null, null, module.getName());
        if (newName == null || newName.isBlank()) {
            return;
        }
        newName = newName.trim();
        if (newName.contains("/") || newName.contains("\\")) {
            JOptionPane.showMessageDialog(this, I18n.t("dialog.nameNoSlash"));
            return;
        }
        Path src = poolDir.resolve(module.getPath());
        Path dst = src.resolveSibling(newName);
        try {
            if (Files.exists(dst)) {
                JOptionPane.showMessageDialog(this, I18n.t("dialog.nameExists"));
                return;
            }
            Files.move(src, dst);
            int idx = module.getPath().lastIndexOf('/');
            String parentPath = idx < 0 ? "" : module.getPath().substring(0, idx);
            String newPath = parentPath.isEmpty() ? newName : parentPath + "/" + newName;
            refreshPool();
            selectModuleByPath(newPath);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, I18n.t("dialog.renameFailed", ex.getMessage()),
                    I18n.t("dialog.error"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deleteModule() {
        Module module = selectedModule();
        if (module == null) {
            JOptionPane.showMessageDialog(this, I18n.t("msg.selectModule"));
            return;
        }
        if (module.getPath().isEmpty()) {
            JOptionPane.showMessageDialog(this, I18n.t("msg.rootNoDelete"));
            return;
        }
        int r = JOptionPane.showConfirmDialog(this,
                I18n.t("dialog.deleteModule.message", module.getName()),
                I18n.t("dialog.confirmDelete"), JOptionPane.YES_NO_OPTION);
        if (r != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            deleteRecursively(poolDir.resolve(module.getPath()));
            refreshPool();
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, I18n.t("dialog.deleteFailed", ex.getMessage()),
                    I18n.t("dialog.error"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deleteRecursively(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.delete(p);
                } catch (IOException ignored) {
                    // 忽略单个文件删除失败，尽力而为
                }
            });
        }
    }

    // ---------- 启用开关 ----------

    private void onSkinChecked(TableModelEvent e) {
        if (e.getType() != TableModelEvent.UPDATE) {
            return;
        }
        int row = e.getFirstRow();
        if (e.getColumn() != 0 || row < 0 || row >= currentSkins.size()) {
            return;
        }
        Skin skin = currentSkins.get(row);
        boolean enabled = Boolean.TRUE.equals(skinTableModel.getValueAt(row, 0));
        skin.setEnabled(enabled);
        config.setDisabled(skin.getCategory(), skin.getFileName(), !enabled);
        saveConfig();
        statusLabel.setText(enabled
                ? I18n.t("status.enabled", skin.getFileName())
                : I18n.t("status.disabled", skin.getFileName()));
    }

    /** 点击「启用」表头：全部已启用则全部禁用，否则全部启用。 */
    private void toggleAllEnabled() {
        Module module = selectedModule();
        if (module == null || module.getSkins().isEmpty()) {
            return;
        }
        boolean allEnabled = module.getSkins().stream().allMatch(Skin::isEnabled);
        setAllEnabled(!allEnabled);
    }

    /** 把当前模块的所有皮肤统一设为启用/禁用。 */
    private void setAllEnabled(boolean enabled) {
        Module module = selectedModule();
        if (module == null) {
            JOptionPane.showMessageDialog(this, I18n.t("msg.selectModule"));
            return;
        }
        List<Skin> skins = module.getSkins();
        if (skins.isEmpty()) {
            JOptionPane.showMessageDialog(this, I18n.t("msg.moduleNoSkins"));
            return;
        }
        for (Skin skin : skins) {
            skin.setEnabled(enabled);
            config.setDisabled(skin.getCategory(), skin.getFileName(), !enabled);
        }
        saveConfig();
        updateSkinList();
        statusLabel.setText(enabled
                ? I18n.t("status.allEnabled", module.getName(), skins.size())
                : I18n.t("status.allDisabled", module.getName(), skins.size()));
    }

    /** 随机启用当前模块的皮肤：每个皮肤各 50% 概率启用；若全被禁用则随机留一个启用。 */
    private void randomEnable() {
        Module module = selectedModule();
        if (module == null) {
            JOptionPane.showMessageDialog(this, I18n.t("msg.selectModule"));
            return;
        }
        List<Skin> skins = module.getSkins();
        if (skins.isEmpty()) {
            JOptionPane.showMessageDialog(this, I18n.t("msg.moduleNoSkins"));
            return;
        }
        Random rnd = new Random();
        int enabled = 0;
        for (Skin skin : skins) {
            boolean on = rnd.nextBoolean();
            skin.setEnabled(on);
            config.setDisabled(skin.getCategory(), skin.getFileName(), !on);
            if (on) {
                enabled++;
            }
        }
        if (enabled == 0) {
            Skin keep = skins.get(rnd.nextInt(skins.size()));
            keep.setEnabled(true);
            config.setDisabled(keep.getCategory(), keep.getFileName(), false);
            enabled = 1;
        }
        saveConfig();
        updateSkinList();
        statusLabel.setText(I18n.t("status.randomEnabled", module.getName(), enabled, skins.size()));
    }

    // ---------- 池刷新 ----------

    private void refreshPool() {
        String keep = selectedModule() == null ? null : selectedModule().getPath();
        try {
            root = SkinPoolScanner.scan(poolDir, config);
            saveConfig();
            statusLabel.setText(I18n.t("status.totalSkins", totalSkins()));
        } catch (IOException e) {
            statusLabel.setText(I18n.t("status.scanFailed", e.getMessage()));
            root = new Module(poolDir.getFileName().toString(), "");
        }
        rebuildTree();
        if (keep != null) {
            selectModuleByPath(keep);
        }
        updateSkinList();
    }

    private int totalSkins() {
        return flatten().stream().mapToInt(m -> m.getSkins().size()).sum();
    }

    private List<Skin> selectedSkins() {
        int[] rows = skinTable.getSelectedRows();
        List<Skin> result = new ArrayList<>();
        for (int row : rows) {
            if (row >= 0 && row < currentSkins.size()) {
                result.add(currentSkins.get(row));
            }
        }
        return result;
    }

    private void updateSkinList() {
        skinTableModel.setRowCount(0);
        Module module = selectedModule();
        currentSkins = (module == null) ? new ArrayList<>() : new ArrayList<>(module.getSkins());
        for (Skin skin : currentSkins) {
            skinTableModel.addRow(new Object[]{skin.isEnabled(), skin.getDisplayName()});
        }
    }

    // ---------- 皮肤增删改（批量） ----------

    private void addSkin() {
        Module module = selectedModule();
        if (module == null) {
            JOptionPane.showMessageDialog(this, I18n.t("msg.selectModule"));
            return;
        }
        if (module.getPath().isEmpty()) {
            JOptionPane.showMessageDialog(this, I18n.t("msg.addSkinNotRoot"));
            return;
        }
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new FileNameExtensionFilter(I18n.t("filter.vpk"), "vpk"));
        fc.setMultiSelectionEnabled(true);
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path targetDir = poolDir.resolve(module.getPath());
        int added = 0;
        int skipped = 0;
        for (java.io.File file : fc.getSelectedFiles()) {
            Path src = file.toPath();
            Path target = targetDir.resolve(src.getFileName().toString());
            try {
                if (Files.exists(target)) {
                    skipped++;
                    continue;
                }
                Files.copy(src, target);
                added++;
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, I18n.t("dialog.copyFailed", ex.getMessage()),
                        I18n.t("dialog.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }
        }
        String keep = module.getPath();
        refreshPool();
        selectModuleByPath(keep);
        statusLabel.setText(skipped > 0
                ? I18n.t("status.addedSkipped", added, skipped)
                : I18n.t("status.added", added));
    }

    private void deleteSkin() {
        List<Skin> selected = selectedSkins();
        if (selected.isEmpty()) {
            JOptionPane.showMessageDialog(this, I18n.t("msg.selectSkins"));
            return;
        }
        int r = JOptionPane.showConfirmDialog(this,
                I18n.t("dialog.deleteSkins.message", selected.size()),
                I18n.t("dialog.confirmDelete"), JOptionPane.YES_NO_OPTION);
        if (r != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            for (Skin skin : selected) {
                Files.deleteIfExists(skin.getFile());
            }
            refreshPool();
            statusLabel.setText(I18n.t("status.deleted", selected.size()));
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, I18n.t("dialog.deleteFailed", ex.getMessage()),
                    I18n.t("dialog.error"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void renameSkin() {
        List<Skin> selected = selectedSkins();
        if (selected.size() != 1) {
            JOptionPane.showMessageDialog(this, I18n.t("msg.renameSingleSkin"));
            return;
        }
        Skin skin = selected.get(0);
        String newName = (String) JOptionPane.showInputDialog(this, I18n.t("dialog.renameSkin.message"),
                I18n.t("dialog.renameSkin.title"), JOptionPane.PLAIN_MESSAGE, null, null, skin.getDisplayName());
        if (newName == null || newName.isBlank()) {
            return;
        }
        if (!newName.toLowerCase().endsWith(".vpk")) {
            newName += ".vpk";
        }
        try {
            Files.move(skin.getFile(), skin.getFile().resolveSibling(newName));
            refreshPool();
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, I18n.t("dialog.renameFailed", ex.getMessage()),
                    I18n.t("dialog.error"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void moveSkin() {
        List<Skin> selected = selectedSkins();
        if (selected.isEmpty()) {
            JOptionPane.showMessageDialog(this, I18n.t("msg.selectSkinsToMove"));
            return;
        }
        Module current = selectedModule();
        List<Module> modules = flatten();
        if (modules.isEmpty()) {
            JOptionPane.showMessageDialog(this, I18n.t("msg.noTargetModule"));
            return;
        }
        String[] paths = modules.stream().map(Module::getPath).toArray(String[]::new);
        String targetPath = (String) JOptionPane.showInputDialog(this, I18n.t("dialog.moveSkin.message"),
                I18n.t("dialog.moveSkin.title"), JOptionPane.PLAIN_MESSAGE, null, paths,
                current == null ? null : current.getPath());
        if (targetPath == null) {
            return;
        }
        Path targetDir = poolDir.resolve(targetPath);
        int moved = 0;
        int skipped = 0;
        try {
            for (Skin skin : selected) {
                if (skin.getFile().getParent().equals(targetDir)) {
                    continue;
                }
                Path dest = targetDir.resolve(skin.getFileName());
                if (Files.exists(dest)) {
                    skipped++;
                    continue;
                }
                Files.move(skin.getFile(), dest);
                moved++;
            }
            refreshPool();
            selectModuleByPath(targetPath);
            statusLabel.setText(skipped > 0
                    ? I18n.t("status.movedSkipped", moved, skipped)
                    : I18n.t("status.moved", moved));
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, I18n.t("dialog.moveFailed", ex.getMessage()),
                    I18n.t("dialog.error"), JOptionPane.ERROR_MESSAGE);
        }
    }

    // ---------- 其他操作 ----------

    private void randomSwitchNow() {
        if (config.gameDir == null || config.gameDir.isBlank()) {
            JOptionPane.showMessageDialog(this, I18n.t("msg.setGameDirFirst"),
                    I18n.t("dialog.hint"), JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            Module latest = SkinPoolScanner.scan(poolDir, config);
            int n = new SkinSwitcher(Path.of(config.gameDir)).switchSkins(latest, new Random());
            statusLabel.setText(I18n.t("status.switched", n));
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, I18n.t("dialog.switchFailed", ex.getMessage()),
                    I18n.t("dialog.error"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void openPoolFolder() {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(poolDir.toFile());
            }
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, I18n.t("dialog.openFolderFailed", ex.getMessage()),
                    I18n.t("dialog.error"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void browseGameDir() {
        JFileChooser fc = new JFileChooser();
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (config.gameDir != null && !config.gameDir.isBlank()) {
            fc.setCurrentDirectory(new java.io.File(config.gameDir));
        }
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            config.gameDir = fc.getSelectedFile().getAbsolutePath();
            gameDirField.setText(config.gameDir);
            saveConfig();
        }
    }

    private void saveConfig() {
        config.gameDir = gameDirField.getText().trim();
        try {
            config.save(AppPaths.configFile());
            statusLabel.setText(I18n.t("status.configSaved"));
        } catch (IOException ex) {
            statusLabel.setText(I18n.t("status.configSaveFailed", ex.getMessage()));
        }
    }
}
