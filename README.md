# L4D2ModSwitcher

每次启动《求生之路2》时，为每个模块（幸存者、武器、药品、投掷物、特感等）各自随机选择一个皮肤 mod，
并自动启动游戏；也可以手动打开图形界面，对随机池做增删改查。界面支持中英双语切换。

## 功能

- **启动即随机**：Steam 启动游戏时，自动为每个模块随机挑一个已启用的皮肤，再拉起游戏。
- **图形界面管理**：新增/重命名/删除模块，批量增删改皮肤，把皮肤移动到其它模块。
- **随机启用**：对某个模块的皮肤按各 50% 概率随机勾选（全禁用时会随机保留一个）。
- **中英双语**：界面文案可切换中文 / English，语言选择自动保存，下次启动沿用。
- **不碰无关文件**：只管理 addons 里 `_switcher_` 开头的文件，不影响你自己放的其他 mod 和创意工坊订阅。

## 目录结构

程序首次运行会自动创建 `mods/`（随机池根目录）。每个文件夹是一个模块，含 .vpk 的文件夹就是随机槽位：

```
mods/
├── Survivors/                幸存者皮肤
│   ├── Bill/  Coach/  Ellis/  Francis/
│   └── Louis/  Nick/  Rochelle/  Zoey/
├── Weapons/                  枪械皮肤（可在其下按枪新建子模块：m60、mp5、uzi …）
├── Melee/                    近战武器皮肤（砍刀、武士刀、消防斧 …）
├── Meds/                     医疗包 / 止痛药 / 肾上腺素 / 除颤器
├── Throwables/               燃烧瓶 / 土制炸弹 / 胆汁罐
├── Props/                    汽油桶 / 丙烷罐 / 氧气瓶 等道具
└── SpecialInfected/          特感皮肤
    ├── Boomer/  Hunter/  Smoker/  Charger/
    └── Spitter/  Jockey/  Tank/  Witch/
```

- **每个含 .vpk 的文件夹就是一个随机槽位**；文件夹可以再套子文件夹（父模块），随机粒度由你决定。
- 模块归属**只看文件夹，不看文件名**。
- 新增模块：GUI 里选中某模块 →「添加模块」；或直接在 `mods/` 下新建文件夹，程序会自动识别。
- 文件夹叫什么名字，界面里就显示什么名字（不随语言切换而翻译）。

## 安装

### 方式一：免安装 exe（推荐，正式分发用）

`L4D2ModSwitcher.exe` 由 jpackage 打包、自带 JRE，对方电脑**不用装 Java**。

1. 运行 `build.bat` 生成 `dist\L4D2ModSwitcher\`，把整个文件夹压缩即可分发。
2. Steam 里 L4D2 右键 → 属性 → 启动选项，填入：

   ```
   "<你的目录>\L4D2ModSwitcher\L4D2ModSwitcher.exe" %command%
   ```

3. 双击 `L4D2ModSwitcher.exe` 打开图形界面，首次打开会自动探测游戏目录；
   如未探测到，点「浏览…」手动指定 Left 4 Dead 2 根目录（含 `left4dead2` 的那层）。

### 方式二：jar + bat（本机需装 Java，适合开发调试）

不想跑 jpackage 时，可以直接用 `mvn package` 出的 fat jar。

1. 把 `target/L4D2ModSwitcher.jar` 和 `L4D2ModSwitcher.bat` 放到同一目录。
2. Steam 启动选项填入 `"<你的目录>\L4D2ModSwitcher.bat" %command%`。
3. 双击 jar（或 `java -jar L4D2ModSwitcher.jar`）打开图形界面。

## 构建

- **fat jar**：`mvn package`，产物 `target/L4D2ModSwitcher.jar`。
- **免安装 exe**：运行 `build.bat`（需要 JDK 16+ 的 jpackage），产物在 `dist\L4D2ModSwitcher\`。

## 配置

程序目录下的 `config.json`（首次运行自动生成）：

| 字段 | 说明 |
| --- | --- |
| `gameDir` | Left 4 Dead 2 根目录（含 `left4dead2` 的那层），可在 GUI 里改 |
| `poolDir` | 随机池目录；留空则用程序旁的 `mods/` |
| `language` | 界面语言：`""` 跟随系统，`"zh"` 中文，`"en"` 英文 |
| `disabledSkins` | 被禁用的皮肤（按模块分组），由 GUI 勾选自动维护 |

## 原理

- 游戏只从 `left4dead2/addons/` 顶层读取 `.vpk`（幸存者、武器、特感等所有 mod 皆如此）。
- 切换时：先删除 addons 里所有 `_switcher_*.vpk`（本工具上次放的），
  再为每个含皮肤且已启用的模块随机挑一个，复制成 `_switcher_<模块路径>_<原名>.vpk`
  （如 `_switcher_Survivors_Bill_xxx.vpk`、`_switcher_Weapons_m60_xxx.vpk`）。
- 不碰 addons 里你手动放的其他 mod，也不碰 `addons/workshop/` 的创意工坊订阅。
