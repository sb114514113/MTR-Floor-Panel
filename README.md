改善了MTR按下Z键选择楼层，现在无需按下Z键即可选择楼层，就像现实乘坐电梯一样

Improved MTR floor selection by pressing the Z key. Now you can select floors without pressing the Z key, just like riding an elevator in real life.

现在的MTR可以直接鼠标右键选择楼层与电梯门的事件，游玩时需要有MTR 4.0.5和YTE云竹交通扩展实现

The current MTR allows you to right-click to select floor and elevator door events. Playing requires MTR 4.0.5 and the YTE Yun Zhu transportation extension.

游玩版本要求:Minecraft 1.20.1 Forge 47.x 

Gameplay Version Requirements: Minecraft 1.20.1 Forge 47.x

这个MOD是由豆包AI Agent生成的，总共修改了36版及以上，里面的菜单语言仅支持中文

This MOD was created by Doubao AI Agent, has been revised 36 times or more, and the menu language only supports Chinese.

以下是部分截图

Here are some screenshots
<img width="1920" height="1080" alt="2026-11-30_20 48 22" src="https://github.com/user-attachments/assets/3f4fe0ea-1e5c-434e-ae1a-0c8cb5f844a7" />
<img width="1920" height="1080" alt="2026-11-30_20 48 45" src="https://github.com/user-attachments/assets/de449156-557f-4456-ac3c-0bb321847c12" />

以下是AI写的

The following was written by AI

# MTR 轿厢操作盘 · mtr_floor_panel **1.13.3**

> **⚠️ 这份 README 是 AI 写的。**
> 文档由 AI 助手（豆包）整理，代码也由 AI 在人的需求与验收下编写。版本、参数与结论都按 1.13.3 的实际代码对过，没实测的地方会写明"未实测"。

> **⚠️ This README was written by an AI.**
> The documentation was compiled by an AI assistant (Doubao); the code was likewise AI-written under human requirements and acceptance. Everything below was checked against the actual 1.13.3 code; anything not tested in game is marked "not tested".

---

## 中文

### 这是什么

照真实电梯 COP（轿厢操作盘）做的 MTR 附加模组：一块不锈钢竖盘 + 黑底红色数码管层显（带 ↑ / ↓ 运行方向箭头）+ 楼层按钮列 + 开门 / 关门 / 长开门 / 警铃 四个辅助键。

不用放方块：站进 MTR 轿厢，盘就出现在侧墙上，跟着轿厢走；**右键按钮直接选层**，不再需要按 `Z` 打开 MTR 自带弹窗（本模组把那个键解绑了）。

轿厢、门、井道、平层全部仍是 MTR 原版，本模组只加内壁操作盘并接管选层，**不需要替换 MTR 的 jar**。

- Minecraft **1.20.1**
- Forge **47.x**（开发环境 47.2.0）
- MTR **4.0.5**（4.0.x 理论上都行，只在 4.0.5 上验证过）
- 可选：云竹交通拓展 YTE（modid `yte`）——装了三个门键直通它的门控，不装也能用

### 操作盘

- **位置**：默认 +X 侧墙（右墙）、靠门那一头；盘面离墙 20 cm，盘底离地 0.78 格。都能用调校器改，也能贴到左墙或正面（对着门的那面墙）
- **尺寸**：8 层以内是 0.30 格宽的窄盘；更多层按列数横向加宽（2 列 ≈ 0.46、3 列 ≈ 0.61 格…），**全部楼层一屏显示，不滚动**
- **层显**：黑底红色七段数码管显示当前楼层；运行时左边出现 ↑ / ↓ 箭头，停下约 1.2 秒后消失
- **楼层按钮**：每列竖排，1 层在最下；**按过才亮橙色，到站自动灭**（复刻真电梯的"选层登记"）
- **防重复登记**：已登记的层再按不会重复下发，只回一行提示，要等车到站、灯灭了才能再按
- **辅助键**（2×2，在楼层列下方）：长开门（门开满后保持不自动关）、警铃、开门（关门途中按反向开回）、关门
- 每次按键都在动作栏回一行结果，例如"开门（云竹门控）""已按下 3 层"

MTR 自带那句"按 … 选择楼层"提示已由本模组清掉（它是 `MainRenderer` 每帧发到动作栏的消息，不走语言文件，所以按渲染时机把显示计时归零）。

### 面板调校器

新物品 **面板调校器**（`mtr_floor_panel:panel_wrench`）。站在轿厢里右键它打开设置界面。**同一台电梯最多挂 4 块盘**，每块独立设置：

| 项目 | 范围 | 默认 |
| --- | --- | --- |
| 面板大小 | 50%–200% | 100% |
| 上下位置 | -0.5 ~ +1.5 格 | 0 |
| 沿墙前后 | ±0.6 格 | 0 |
| 离轿厢壁 | 0–60 cm | 20 cm |
| 贴哪面墙 | 右墙 / 左墙 / 正面 | 右墙 |

- 拖动即时生效，不用退出重进；GUI 缩放大时内容区可滚轮翻页，标题和底部按钮固定
- 「仅这块盘恢复默认」只重置当前这块；底部「全部恢复默认」清空整台电梯；`Shift + 右键` 快速恢复默认
- 设置**按电梯 id 分别保存**，纯客户端渲染，存档在 `config/mtr_floor_panel-panelprefs.json`

### 楼层按钮编辑

调校器界面里的「编辑楼层按钮（N 个）」进入按钮编辑页，每块盘各自一套：

- **改键面文字**（`1` → `G`、`2` → `2F`，最多 6 字符）
- **改这个键去第几层**：字和目标楼层是分开的两件事
- 支持加键 / 删键 / 恢复默认；新加的键没填字时，键面自动兜底显示对应楼层号

### 命令

| 命令 | 作用 |
| --- | --- |
| `/mtrpanel shake` | 查看当前抗抖模式（`raw` / `lerp` / `exp` / `ride`） |
| `/mtrpanel shake raw\|lerp\|exp\|ride` | 切换抗抖模式（默认 `raw`） |
| `/mtrpanel jit` | 开关抖动采样；关的时候输出"帧数 / 轿厢位移次数 / 屏幕像素位移 / 相机落后玩家 / 角度最大跳" |
| `/mtrpanel diag` | 打印客户端与服务端两侧电梯的倒计时和门状态，判断门指令有没有落到服务端 |
| `/mtrpanel next` | 抗抖模式循环切换 |

### 关于抖动（1.13.3 的做法）

MTR 骑在轿厢里渲染时，`RenderVehicles#getRenderPositionAndRotation` 把轿厢锚到"玩家在轿厢内的偏移"上——也就是**轿厢不是按世界坐标画，而是按玩家画的**。

- 面板用世界坐标画、轿厢用玩家画，两者不是同一参照系，相机晚多少面板就抖多少，这是前几版反复抖的根因
- **1.13.3 的解法**：面板也以"玩家当前位置 + 眼睛高度"为原点（`sx = car.cx() - eye.x`），和轿厢同帧同参照系，抖动基本消失，高度也与进轿厢前一致
- 早期那套面板侧滤波（指数收敛 / 中值 / 死区 / 相机锚定）已被实机否决，不要回头

### 从源码构建

```bash
# 需要 JDK 17
export JAVA_HOME=<你的 JDK 17>
export PATH=$JAVA_HOME/bin:$PATH

# MTR 4.0.5 的 jar 放到 libs/MTR.jar（仅 compileOnly，不打包）
./gradlew build --console=plain --no-daemon
# 产物：build/libs/mtr_floor_panel-<版本>.jar
```

源码目录 `mtr-panel-1.13.3-src/` 由 1.13.3 的 jar 反编译还原，SRG 名已还原为官方名，实测 `BUILD SUCCESSFUL`，class 清单与原 jar 完全一致（38 个类）。

渲染核心是 `client/InCarPanel.java`（电梯定位、面板绘制、抗抖模式、`jit` 采样都在这里），命令注册在 `client/ClientSetup.java`。

### 已知限制

- 纯客户端渲染：多人服务器里别人看不到你的盘（选层指令仍正常发到服务端）
- 只支持 MTR 的电梯（`Lift`），不支持其它模组的移动平台
- 抖动已到"不仔细看察觉不到"的程度，但**没有做过严格的帧级测量验收**
- 只在 Forge 1.20.1 + MTR 4.0.5 上实测过

---

## English

### What it is

A MTR add-on that adds a realistic elevator COP (car operating panel) inside the lift car: a stainless steel panel with a red seven-segment floor display (with ↑ / ↓ direction arrows), a column of floor buttons, and four auxiliary keys — door open / door close / door hold / alarm.

No block placement needed: step into an MTR lift car and the panel appears on the side wall and rides with the car. **Right-click a button to call a floor** — no `Z` GUI anymore (this mod unbinds that key).

The car, doors, shaft and levelling all stay stock MTR. This mod only adds the interior panel and takes over floor selection; **you do not replace MTR's jar**.

- Minecraft **1.20.1**
- Forge **47.x** (developed on 47.2.0)
- MTR **4.0.5** (4.0.x should work; only 4.0.5 tested)
- Optional: Yunzhu Transit Expansion (YTE, modid `yte`) — if present, the door keys drive its door control; works without it too

### The panel

- **Placement**: default +X side wall (right wall), near the door end; face 20 cm off the wall, bottom 0.78 blocks above the floor. All adjustable, and it can go on the left wall or the front wall (facing the door)
- **Size**: 0.30 blocks wide up to 8 floors; wider as columns are added (2 columns ≈ 0.46, 3 ≈ 0.61…). **All floors on one screen, no scrolling**
- **Display**: black background, red seven-segment current floor; while moving an ↑ / ↓ arrow shows and clears about 1.2 s after stopping
- **Floor buttons**: vertical columns, floor 1 at the bottom; **a button lights orange only after you press it and clears on arrival** — like a real elevator's call registration
- **No duplicate calls**: pressing an already-registered floor only prints a hint; wait for arrival
- **Auxiliary keys** (2×2 under the floor columns): hold-open (stays open after fully opening), alarm, open (reverses a closing door), close
- Every press prints one line to the action bar, e.g. "Opening (YTE door control)" / "Floor 3 pressed"

MTR's own "press … to select floor" hint is suppressed (MTR pushes it to the action bar every frame from `MainRenderer`; the mod zeroes the display timer during rendering).

### Panel calibrator

New item **Panel Wrench** (`mtr_floor_panel:panel_wrench`). Right-click it inside a car to open the settings screen. **Up to 4 panels per lift**, each configured independently:

| Option | Range | Default |
| --- | --- | --- |
| Scale | 50%–200% | 100% |
| Vertical offset | -0.5 to +1.5 blocks | 0 |
| Along-wall offset | ±0.6 blocks | 0 |
| Distance from wall | 0–60 cm | 20 cm |
| Wall | right / left / front | right |

- Dragging applies live, no restart needed; the content area scrolls at large GUI scales with title and footer pinned
- "Reset this panel" resets only the selected one; "Reset all" clears the whole lift; `Shift + right-click` resets instantly
- Settings are stored **per lift id**, purely client-side, in `config/mtr_floor_panel-panelprefs.json`

### Button editing

"Edit floor buttons (N)" in the calibrator opens the button editor, per panel:

- **Change the button label** (`1` → `G`, `2` → `2F`, up to 6 chars)
- **Change which floor it calls** — label and target are independent
- Add / delete / restore buttons; a new button without a label falls back to its floor number

### Commands

| Command | Purpose |
| --- | --- |
| `/mtrpanel shake` | Show the current anti-jitter mode (`raw` / `lerp` / `exp` / `ride`) |
| `/mtrpanel shake raw\|lerp\|exp\|ride` | Switch mode (default `raw`) |
| `/mtrpanel jit` | Toggle jitter sampling; when stopped it reports frames / car position changes / on-screen pixel drift / camera lag behind player / max angular jump |
| `/mtrpanel diag` | Dump client-side and server-side lift countdown and door state |
| `/mtrpanel next` | Cycle the anti-jitter mode |

### About the jitter (the 1.13.3 approach)

When you ride an MTR lift, `RenderVehicles#getRenderPositionAndRotation` anchors the car to the player's offset inside it — **the car is not drawn in world space, it is drawn relative to the player**.

- A panel drawn in world space lives in a different reference frame, so every bit of camera lag shows up as shake — the root cause of several earlier attempts
- **1.13.3 solution**: anchor the panel to the player's current position plus eye height (`sx = car.cx() - eye.x`), the same frame the car uses, in the same render frame. Shake essentially disappears and the panel keeps the height it had before entering the car
- The earlier panel-side filtering (exponential smoothing, median, deadband, camera anchoring) was tested and rejected in game — don't go back to it

### Building from source

```bash
# JDK 17 required
export JAVA_HOME=<your JDK 17>
export PATH=$JAVA_HOME/bin:$PATH

# Put MTR 4.0.5's jar at libs/MTR.jar (compileOnly, not bundled)
./gradlew build --console=plain --no-daemon
# Output: build/libs/mtr_floor_panel-<version>.jar
```

The source tree `mtr-panel-1.13.3-src/` was decompiled from the 1.13.3 jar with SRG names restored to official names. Verified `BUILD SUCCESSFUL` with an identical class list (38 classes) to the original jar.

The rendering core is `client/InCarPanel.java` (lift lookup, panel drawing, anti-jitter modes, `jit` sampling); command registration is in `client/ClientSetup.java`.

### Known limitations

- Client-side rendering only: other players don't see your panel (floor calls still reach the server normally)
- MTR lifts only (`Lift`), no support for other mods' moving platforms
- Jitter is at a "you won't notice unless you stare" level, but **no strict per-frame measurement acceptance was done**
- Only tested on Forge 1.20.1 + MTR 4.0.5

---

*Documentation and code by AI; requirements and acceptance by the human user. / 文档与代码由 AI 编写，需求与验收由人决定。*

> （注：部分内容由豆包 AI 生成）
