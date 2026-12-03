# MTR Floor Panel · 电梯楼层面板

本MOD是为了解决MTR电梯选择楼层需要按下Z键选择的麻烦

This MOD is designed to solve the hassle of having to press the Z key to select a floor in MTR elevators

现在可以像现实世界一样使用电梯/维护电梯了

Now you can use elevators/maintain elevators just like in the real world

本MOD是sb114514113提出想法，由豆包AI Agents写代码制作的，于2026/11/29开始制作，迭代40多次，项目代码遵循MIT

This MOD is an idea proposed by sb114514113, coded and created by Doubao AI Agents. It started production on 2026/11/29, has gone through more than 40 iterations, and the project code follows the MIT license

以下是游戏部分截图

The following are some screenshots of the game
<img width="1920" height="1080" alt="2026-12-03_22 11 10" src="https://github.com/user-attachments/assets/d1b83357-600d-4c67-bc09-fcc3b7aba6e4" />
<img width="1920" height="1080" alt="2026-12-03_22 12 05" src="https://github.com/user-attachments/assets/c1bd8654-3738-413c-b0ee-db42a4740a99" />
<img width="1920" height="1080" alt="2026-12-03_22 12 25" src="https://github.com/user-attachments/assets/3583cfa3-47ff-454f-9002-b04e60ed5349" />
以下是AI写的README

The following is a README written by AI

# mtr_floor_panel · 电梯楼层面板 / Elevator Floor Panel

> **本 README 由 AI 撰写**（Doubao / 豆包 AI 助手）。代码同样由 AI 与用户多轮协作迭代产出，实机验收以用户测试为准。
> **This README is written by an AI** (Doubao AI assistant). The code was also produced through multi-round AI–user collaboration; real in-game testing is the source of truth.

Minecraft 1.20.1 · Forge 47.x · MTR 4.0.5 · YTE（云竹）1.0.2
当前版本 / Current version: **1.20.6**

---

## 中文

### 这是什么

给 MTR 的电梯加两样东西：

1. **轿厢内操作盘**：贴在轿厢内壁上的一块虚拟面板，带楼层键、开门/关门/常开门/报警键，按贴在电梯的右墙 / 左墙 / 正面 / 背面（四种贴法，可在调校界面切换），一面车最多挂 4 块。
2. **电梯机房控制柜方块**：一个独立方块，正面本身就是一块操作面板（没有 GUI），右键直接点在按钮上，用来在机房/井道外选层、开关门、一键清空已选楼层。

### 功能

轿厢面板：

- 楼层键按电梯实际楼层号渲染，按下的键会亮；再点一次同一个键可取消（双击取消，400ms 窗口，和 YTE 的 Z 键界面一致）
- 开门 / 关门 / 常开门：完全走 YTE 的门控通道（`PacketLiftDoorControl`），面板不参与门逻辑
- 面板可贴四面墙，位置/抖动已在 1.13.7 定稿（玩家眼高锚定 + 像素吸附）

机房控制柜方块：

- 正面一排功能键：`开门` `关门` `常开` `清空`
- 下面 4 列 × 5 行 = 20 个楼层键，按实际楼层渲染，按下的会亮，底部 `◀ 页码 ▶` 翻页（100 层 = 5 页）
- `清空`：服务端在 `Lift#tick` 最开头一次性清空整台电梯的指令表，所有已选楼层熄灭，电梯就地减速
- 接管范围：方块 32 格内最近的电梯

### 安装

1. 把 `mtr_floor_panel-1.20.6.jar` 丢进 `mods/`
2. 依赖：MTR 4.0.5、YTE 1.0.2（**门控依赖 YTE**，不装 YTE 只有楼层能用）
3. 进游戏，创造物品栏有「面板调校器」和「电梯机房控制柜」

### 从源码构建

```bash
# JDK 17
mkdir -p libs && cp /path/to/MTR-forge-4.0.5+1.20.1.jar libs/MTR.jar
gradle build      # 产物 build/libs/mtr_floor_panel-<ver>.jar
```

- `libs/MTR.jar` 只是编译依赖（`compileOnly`），**不打包**，压缩包里也没有它
- `mods.toml` 必须位于 `src/main/resources/META-INF/mods.toml`（放到 resources 根会被打进 jar 根，Forge 直接加载不到，表现为 mod 完全消失）

### 结构

```
src/main/java/com/pixel/mtrpanel/
├── ModBlocks.java            方块/物品/方块实体/创造标签注册
├── ModNetwork.java           自定义通道（门指令、清楼层、清空全部）
├── block/                    机房控制柜方块 + 方块实体
├── client/
│   ├── InCarPanel.java       轿厢面板：几何、渲染、命中、点击分发
│   ├── MachinePanel.java     机房柜面板：贴方块正面渲染 + 局部坐标命中
│   ├── ZScreenBridge.java    把点击转发进 MTR 的 Z 键选层界面
│   ├── YteBridge.java        YTE 门指令 / 取消楼层 / 长开门状态
│   ├── MtrBridge.java        最近电梯解析、楼层按下
│   ├── PanelPrefs*.java      面板调校（位置、缩放、按钮表）
│   └── DoorControl / DoorQueue / DoorKeeper   旧门控实现（现役路径基本不走）
├── lift/MachineRoomServer.java   “清空”的一次性服务端标记
└── mixin/LiftMachineRoomMixin.java  Lift#tick HEAD 消费清空标记
```

### 关键实现说明

- **楼层按下去怎么生效**：`ZScreenBridge` 反射调用 `LiftSelectionScreen#onPress(item, index)`，也就是玩家按 Z 键打开的那个选层界面里，点楼层时走的方法本体（内部 `PressLift.add(...)` + `PacketPressLiftButton`）。面板只是那个界面的遥控器。
- **门怎么开**：反射调用 YTE 注入进同一个界面的 `yte$sendDoorCommand(Command)`，和界面里那三个门按钮同一条处理。
- **为什么门不自己做**：MTR 的 `Lift#tick` 里「cd 归零 + 指令表非空」就起步，没有额外缓冲；自研门逻辑反复跟 YTE 打架（1.13.8–1.18.0 的血泪史）。最终全部交给 YTE。
- **清空为什么需要 mixin**：YTE 的取消楼层只在「停稳且精确对层」时生效，运行中直接被丢弃，清不掉正在跑的呼叫，所以改在 `Lift#tick` 开头直接清指令表。

### 已知限制

- 楼层/门/清空都是**客户端发命令**的路子，单机与正常联机可用；专用服务器上「清空」依赖 mixin 生效（配置里 `required: false`，失败只降级不崩）
- 电梯必须与方块/玩家相距 32 格内才能被接管
- 检修慢车、点动上下这类"真机房"功能已被砍掉：MTR 的电梯模型不吃这套，硬做只能在井道中间停车、体验很差

---

## English

### What it is

Two additions for MTR elevators:

1. **In-car control panel** – a virtual panel on the cabin wall with floor buttons plus open / close / hold-open / alarm, mountable on the right wall, left wall, front or back of the car (switchable in the tuning screen), up to 4 panels per car.
2. **Machine room cabinet block** – a standalone block whose front face *is* the panel (no GUI). Right-click the buttons directly to select floors, work the doors, or clear every pressed floor.

### Features

In-car panel:

- Floors render with their real numbers; pressed keys light up; clicking the same key twice cancels it (400 ms window, same as YTE's Z-key screen)
- Open / close / hold-open go straight through YTE's `PacketLiftDoorControl`; the panel owns no door logic
- Four mounting sides; position/jitter finalised in 1.13.7 (player eye-height anchor + pixel snapping)

Machine room cabinet:

- Top row: `open` `close` `hold` `clear`
- Grid of 4 × 5 = 20 floor keys with real floor numbers, lit when pressed; `◀ page ▶` paging at the bottom (100 floors = 5 pages)
- `clear`: the server wipes the lift's whole instruction list at the head of `Lift#tick`, so all pressed floors go dark and the car decelerates in place
- Takes over the nearest lift within 32 blocks

### Install

1. Drop `mtr_floor_panel-1.20.6.jar` into `mods/`
2. Requires MTR 4.0.5 and YTE 1.0.2 (door control **depends on YTE**; without it only floors work)
3. In game: the creative tab holds the panel wrench and the machine room cabinet

### Build from source

```bash
# JDK 17
mkdir -p libs && cp /path/to/MTR-forge-4.0.5+1.20.1.jar libs/MTR.jar
gradle build      # output: build/libs/mtr_floor_panel-<ver>.jar
```

- `libs/MTR.jar` is compile-only and is **not** packaged; it is not included in the source zip
- `mods.toml` must live at `src/main/resources/META-INF/mods.toml`

### How it works (short)

- Floor presses: `ZScreenBridge` reflectively calls `LiftSelectionScreen#onPress`, the very method the Z-key GUI uses (`PressLift.add` + `PacketPressLiftButton`). The panel is just a remote control for that screen.
- Door presses: reflectively call YTE's `yte$sendDoorCommand` injected into the same screen – identical to its three door buttons.
- Why no custom door logic: `Lift#tick` starts moving as soon as the cool-down hits zero and the instruction list is non-empty; every homemade door implementation ended up fighting YTE (see versions 1.13.8–1.18.0). Doors are 100 % YTE now.
- Why `clear` needs a mixin: YTE's floor cancel only applies when the car is stopped exactly at a floor; mid-run requests are dropped, so the wipe happens at the head of `Lift#tick`.

### Known limits

- All commands are client-issued; works in single player and normal multiplayer. On a dedicated server the `clear` feature relies on the mixin (`required: false`, so a failure degrades instead of crashing).
- The lift must be within 32 blocks of the panel/block.
- Inspection mode and jog up/down were removed: MTR's lift model does not support it, and forcing it left the car parked mid-shaft.

---

*README written by AI · README 由 AI 撰写 · 2026-12*

> （注：部分内容由豆包 AI 生成）
