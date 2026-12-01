# mtr_floor_panel 1.13.3 源码（反编译还原）

本目录源码由 `mtr_floor_panel-1.13.3.jar` 反编译得到（Vineflower），再做了一步 **SRG 名 → 官方名** 还原
（jar 经 ForgeGradle reobf 后字段/方法名是 `f_xxxxx_` / `m_xxxxx_`，直接用 org.gradle 的
`build/reobfJar/mappings.tsrg` 反查替换）。

已实测：`./gradlew build` BUILD SUCCESSFUL，产物 class 清单与原 jar 完全一致（38 个 class，无缺漏）。

## 编译

```bash
export JAVA_HOME=<你的 JDK 17>
export PATH=$JAVA_HOME/bin:$PATH
./gradlew build --console=plain --no-daemon
```

- `libs/MTR.jar`（MTR 4.0.5 本体，仅 `compileOnly`、不打包）**没有放进压缩包**（81MB）。
  编译前把它放到工程根目录的 `libs/` 下即可。
- 产物：`build/libs/mtr_floor_panel-1.13.3-recompiled.jar`
- 想改版本号：`gradle.properties` 里的 `mod_version`（`mods.toml` 里的 version 也一并改）。

## 结构

- `com/pixel/mtrpanel/`：主模组、方块、网络、面板布局
- `com/pixel/mtrpanel/client/`：渲染核心 `InCarPanel`（电梯定位 + 面板绘制 + 抖动/抖动采样）、
  调校界面 `PanelPrefsScreen`、楼层按钮编辑 `FloorButtonsScreen`、门控制 `DoorControl/DoorQueue`、
  MTR 桥接 `MtrBridge`、云竹 `YteBridge`
- `src/main/resources/assets`：语言文件与扳手贴图

## 与 1.13.3 原始行为的差异

无。源码是从该 jar 直接还原的，锚点逻辑就是 1.13.3 的那套（`car - 玩家眼睛位置`），没有加任何锚点开关。
