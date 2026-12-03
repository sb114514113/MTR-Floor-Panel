# mtr_floor_panel 1.13.3 源码（反编译还原，可编译）

来源：`mtr_floor_panel-1.13.3.jar`（md5 1fd9ecf518f51229b85e6c9b6c245745）
流程：Vineflower 反编译 → 用 ForgeGradle reobf 映射把 `f_xxxxx_` / `m_xxxxx_` 还原成官方名 → 用 Gradle 重新构建。

## 编译

- JDK 17
- `libs/MTR.jar` = MTR 4.0.5 本体（compileOnly，不打包；压缩包里未含，需自行放入）
- 命令：`gradle build`（或 `./gradlew build`）

已验证：`BUILD SUCCESSFUL`，产物 38 个 class，与原 jar class 清单完全一致；非 class 文件除 MANIFEST 外逐字节相同。

## 注意（曾踩过的坑）

`mods.toml` 必须在 `src/main/resources/META-INF/mods.toml`。放在 resources 根目录会被打进 jar 根，Forge 加载不到这个 mod，
表现就是"面板没了、MTR 那句'按…选择楼层'提示回来了"。

## 结构

- `com/pixel/mtrpanel/` 主模组、方块、网络、面板布局
- `com/pixel/mtrpanel/client/` 渲染核心 `InCarPanel`、调校界面、楼层按钮编辑、门控制、MTR/云竹桥接
- `src/main/resources/assets/` 语言文件与贴图（含 `assets/mtr/lang/*.json`，这是覆盖 MTR 自带文案用的）
