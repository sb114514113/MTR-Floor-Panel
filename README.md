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
[README.md](https://github.com/user-attachments/files/35619368/README.md)
以下是AI写的

The following was written by AI

# MTR 轿厢操作盘 · mtr_floor_panel 1.11.7

> **这份 README 是 AI 写的。** 由 AI 助手（豆包）在开发过程中随手记录并整理，跟着 1.0.0 → 1.11.7 每次改动更新；代码同样由 AI 编写，需求、取舍和验收由人（也就是你）决定。文中有对"验证到什么程度"的诚实标注，没实测的地方会写明没实测。

照真电梯 COP 做的轿厢操作盘：一块不锈钢竖盘 + 黑底红色数码管层显（带运行方向箭头）+ 一列楼层按钮 + 开门 / 关门 / 长开门 / 警铃 四个辅助键。

不用放方块，站进 MTR 轿厢它就在侧墙上，跟着轿厢走；**右键按钮直接选层**，不用按 Z 开那个弹窗（本模组把 Z 键解绑了）。

- Minecraft **1.20.1**、Forge **47.2.0**（47.x 均可）、MTR **4.0.5**
- 轿厢、门、井道、平层全部还是 MTR 原版；本模组只加内壁操作盘 + 接管选层，**不需要替换 MTR 的 jar**
- 可选：云竹交通拓展（YTE，modid `yte`）——装了就让三个门键直通它的门控，不装也能用（见第 2 节）

![操作盘](轿厢操作盘.png)

---

## 1. 操作盘

- **位置**：默认 +X 侧墙（右墙）、靠门那一头；盘面离侧墙 **20 cm**，盘底离地 0.78 格；这四项都可以用调校器改，也可以贴到**左墙**或**正面（对着门的那面墙）**
- **尺寸**：8 层以内是 0.30 格宽的窄盘（真 COP 比例）；超过 8 层按列数横向加宽（2 列 ≈ 0.46、3 列 ≈ 0.61、4 列 ≈ 0.76、5 列 ≈ 0.91 格…），**始终全部楼层一屏显示，不滚动**
- **外观**：整块底板 + 一圈细边框 + 八边形按键，没有多余装饰纹路（1.9.0 起去掉了拉丝竖条）
- **层显**：黑底红色七段数码管显示当前楼层；电梯在走时层显左边出现 ↑ / ↓ 红色箭头，停下 1.2 秒后箭头消失
- **楼层按钮**：每列竖排、1 层在最下，超过 8 层自动分成多列；数字白色；**按过才亮橙色，到站自动灭**（复刻真电梯的选层登记，不是"到哪层哪层亮"）
- **防重复登记**：同一层按过之后灯亮着，再按不会重复下发指令（只回一行"已登记，等它先到站"），要等车真的到那一层、灯灭了才能再按
- **辅助键**（2×2，在楼层列下面）：
  - 上排左：**长开门**——门关着时按会先把门开起来，开满后**一直保持不再自己关**；想关就按关门
  - 上排右：**警铃**（铃铛）
  - 下排左：**开门**——门在关的过程中按会**反向开回**（跟真电梯一样，不跳帧）
  - 下排右：**关门**——门立刻开始关，关完电梯就能走

右键任意键，动作栏都会回一行结果（"开门（云竹门控）""已按下 N 层"之类）。

轿厢里 MTR 自带那行"按…选择楼层"提示（Z 键解绑后显示成"按未指定选择楼层"）已由本模组清掉：它是 MTR `MainRenderer` 每帧发到动作栏的一条消息，不走资源包语言文件，所以我们在渲染阶段检测到这句就把动作栏显示计时归零。玩家自己的动作栏提示内容不同，不会被误清。

## 1.1 面板调校器（1.11.0 新增）

新物品 **面板调校器**（`mtr_floor_panel:panel_wrench`，创造模式物品栏里就是本模组那一页），站在轿厢里**右键**它，弹出设置界面。**同一台电梯最多可以挂 4 块盘**，界面上「＋ 再加一块 / － 删掉这块」切换，每块盘各自独立设置下面这些项：

| 项目 | 范围 | 默认 | 说明 |
| --- | --- | --- | --- |
| 面板大小 | 50%–200% | 100% | 整体等比缩放（按钮、层显、间距一起变） |
| 上下位置 | -0.5 ~ +1.5 格 | 0 | 盘底相对地面 0.78 格，往下/往上挪 |
| 前后位置（沿墙） | ±0.6 格 | 0 | 沿侧墙往里/往外滑，改的是靠门还是靠里 |
| 离轿厢壁 | 0–60 cm | 20 cm | 盘体离侧墙的距离，贴墙就调小 |
| 贴哪面墙 | 右墙 / 左墙 / **正面（对着门的墙）** | 右墙 | 点一下轮换；贴正面时盘面沿轿厢宽度展开 |

- 面板选择：顶部一排「1·右墙 / 2·正面 …」按钮，点哪块就改哪块；新加的盘会自动挑一面还没被占用的墙
- 拖动**即时生效**，面板就在背后跟着变，不用退出重进
- 界面在 GUI 缩放很大（元素放大）时也不会顶出屏幕：内容区可**滚轮上下翻**，标题和「全部恢复默认 / 完成」固定在上下不跟着滚
- 「**仅这块盘恢复默认**」只重置当前选中的那块，其它盘不动；底部「全部恢复默认」才是整台电梯清空
- **Shift + 右键**：把这台电梯的面板一键恢复默认（20cm / 100% / 右墙）
- 设置**按电梯 id（lift id）分别保存**，只影响你本地看到的面板（纯客户端渲染）；存档 `config/mtr_floor_panel-panelprefs.json`
- 换电梯、换车厢尺寸都各管各的，不会串味

## 1.2 楼层按钮编辑（1.11.3 新增）

调校器界面里多了「**编辑楼层按钮（N 个）**」，点开进按钮编辑页。按钮是**每块面板各自一套**，先在上面选中要改的那块盘。

- **改键面数字**：上面滑块挑「第几个键」，输入框改它印的字（`1` → `G`、`2` → `2F`，最多 6 个字符），点「应用文字」
- **改它去第几层**：中间滑块「这个键去第几层」单独调这个键实际呼叫的楼层——字和楼层可以分开设
- **加键**：在最下面加一个，默认接在最后一层后面
- **删键**：删掉选中的那个，只从这块盘上消失，电梯本身的楼层不变
- **恢复 MTR 楼层**：一键退回按电梯真实楼层自动排的那套（L 形按钮列还是原来的味道）

第一次打开编辑页会按电梯现有楼层自动铺一份，直接在它上面改。改乱之后按到对不上层的键，只回一行「这个键没对到电梯的楼层」，不会给电梯乱发指令。

## 2. 开关门是怎么做到真的（关键）

扒开 MTR 4.0.5 的门才发现：MTR 电梯的门**没有独立状态**，门位完全由 `Lift` 里一个倒计时字段 `stoppingCoolDown` 算出来（`getDoorValue()` 把 5700→0 切成四段：5700~4100 开门、4100~2100 全开、2100~500 关门、500~0 关死）。这个字段是核心库里的普通字段，而且**会被同步给客户端**——谁改它，门就是真动。

玩家截图里 Z 界面那三个门键（"延时关门 / ◀▶ / ▶◀"）不是 MTR 自带的，是 **YTE** 给 `LiftSelectionScreen` 混入的。所以现在三个门键走的是和 YTE 完全同一条路：

1. 先改本地这份电梯的倒计时（门立刻在眼前动起来）
2. `beginClientOpenPrediction`（之后服务端同步包带回旧倒计时时不会把门弹回去）
3. `new PacketLiftDoorControl(liftId, OPEN / CLOSE / HOLD_OPEN)` → `sendPacketToServer`

只发第 3 步是不行的：YTE 服务端 OPEN 分支要求"速度 0 且正好停在楼层"，否则命令被静默丢弃——这就是早期"关门可以、开门没反应"的原因。

**长开门**还有一层自己的兜底：YTE 的"延时关门"开关默认是关的（只能在电梯配置界面勾选），关着时它的 `HOLD_OPEN` 整条不执行。所以按下长开门后，本模组每 250 ms 自己把服务端 + 本地倒计时钉住：

| 当前状态 | 目标 |
|---|---|
| 门位 ≥ 0.98 | 钉在 4100（全开区间，门不会自己关） |
| 正在关（倒计时 > 4100） | 拉回来继续开 |
| 门已关死（倒计时 ≤ 500） | 推到 5700，重新开起来 |

一直保持到你按关门。这一条同时修掉了"第一次进游戏按长开门没反应、第二次才灵"的问题（刚进世界门是关死的，旧逻辑把这种状态当成"保持没意义"直接丢掉了）。

强制结束保持：按关门。

## 3. 安装

`mods/` 放两个 jar：

- `MTR-forge-4.0.5+1.20.1.jar`（原版，不改）
- `mtr_floor_panel-1.9.5.jar`（约 84 KB，无前置）

装了 YTE 就自动走它的门控包，没装则走本模组自己的队列实现。

**多人服务器**要服务端也装本模组（门指令走内置网络包 `mtr_floor_panel:door`）。

## 4. 诊断

进游戏后执行：

```
/mtrpanel diag
```

会打印电梯 id、客户端门位 + 倒计时、`云竹 延时关门开关=… 保持中=…`、服务端倒计时（拿不到会显示"找不到这份电梯（反射链路没走通）"）。

日志里 `[mtr_floor_panel]` 开头的行是门控/渲染的调试信息，出问题把那段发我。

## 5. 验证状态（说实话版）

已在你那边实测通过的：

- 轿厢内右键选层、选层灯亮灭、防重复登记 ✓
- 开门 / 关门 / 长开门（含刚进世界第一次就按长开门）✓
- 面板外观：无拉丝条纹、位置平滑（跑车时不抖）、离墙 20 cm ✓
- 动作栏"按…选择楼层"提示已清除 ✓
- 多面板、正面贴盘、关门中按长开门不抽搐（1.11.1 / 1.11.2）✓

1.11.3 的按钮编辑：`compileJava` / `build` 通过，逻辑已自查（键面字与真实楼层分开存、越界按键只回提示）；具体手感还没在你机器上跑过，改了数字发现不对直接说。

开发侧验证：dev 客户端 + 假轿厢渲染；真 MTR `Lift` 离线跑门时序（开门途中按关门 → 先开到位再关；长开门保持 45 秒不自己关）；网络包握手 `Channel 'mtr_floor_panel:door' … ACCEPTED`。

## 6. 源码

`mtr_floor_panel-1.11.7-src.zip`

- `client/InCarPanel.java` —— 找轿厢、盘面几何、渲染（盘体/数码管/箭头/八边形按钮/图标/文字）、位置平滑、选层灯、射线检测、按键分发、长开门保持
- `client/YteBridge.java` —— 直通 YTE 的 `PacketLiftDoorControl`（三步走：本地倒计时 + 开门预测 + 发包）
- `client/DoorControl.java` —— 门时序常量 + 反射改服务端 `stoppingCoolDown`（`Init.main → main.simulators → liftIdMap`）
- `client/DoorQueue.java` —— 没装 YTE 时的门指令队列
- `client/LiftSelectionPort.java` —— 1:1 移植原版 `LiftSelectionScreen` 的选层逻辑
- `client/ActionBar.java` —— 清掉 MTR 那行动作栏提示
- `client/MtrBridge.java` —— 找电梯、读楼层、发 `PressLift`
- `client/ClientSetup.java` —— 渲染阶段、右键拦截、tick、解绑 Z
- `client/PanelPrefs.java` / `PanelPrefsScreen.java` —— 每台电梯的面板列表（最多 4 块）与调校界面
- `client/FloorButtonsScreen.java` —— 楼层按钮编辑页（改字 / 改层 / 加删 / 恢复默认）
- `item/PanelWrenchItem.java` —— 面板调校器物品
- `client/PanelLayout.java` —— 多列铺开的列/行计算（100 层也是全部一屏、不滚动）
- `ModNetwork.java` —— `mtr_floor_panel:door` 包，多人服务器下发用

构建：`./gradlew build`（JDK 17）。

---

## 版本变更（近期）

- **1.9.0**：去掉面板拉丝竖条；轿厢坐标每帧平滑（55% 收敛，位移 >1.2 格直接归位）修掉跑车时面板抖动
- **1.9.1 / 1.9.2**：清掉轿厢里"按未指定选择楼层"动作栏提示（真正生效在 1.9.2，1.9.1 的判断条件写错了）
- **1.9.2**：长开门第一次进游戏按下去没反应的问题（门关死时不再丢弃保持，改为重新开门）
- **1.9.3 / 1.9.4 / 1.9.5**：面板离墙距离 5 cm → 15 cm → 20 cm
- **1.11.7**：修「左墙那块盘的层显数字是反的」——左墙是从背面看整块盘，横向坐标要沿盘宽镜像；现在数字/箭头/图标/键面文字和点击判定都按同一套镜像走，左墙读数和右墙一样正
- **1.11.6**：①修「新加的面板 / 新加的键看不到字」——文字绘制原来只会朝一个方向（右墙），挂左墙或正面时字面背对轿厢、被背面剔除掉了，现在按贴哪面墙翻转向内；键面文字为空时兜底显示楼层号；②面板抖动改为**连续指数跟随 + 超差立刻瞬移**（偏差超过 0.12 格直接归位，不再"追一段"；收敛曲线跟帧率无关，避免高帧率下每 tick 追到就停再跳）
- **1.11.5**：去掉界面里多余的说明文字（「滚轮往下翻」「改完文字点应用文字」这类），界面只剩标题、控件和滚动条
- **1.11.4**：调校界面改成**可滚动**（GUI 缩放调大时不再溢出屏幕，标题/底部按钮固定），并修「电梯运行时面板仍轻微抖」——原来按每帧 55% 追 tick 数据，高帧率下每 tick 追到就停、下个 tick 再跳一次；改为按 `partialTick` 在「上一 tick → 当前 tick」之间插值，和游戏相机逐帧插值的节奏对齐
- **1.11.3**：调校器里加「编辑楼层按钮」——每块盘可以单独改键面数字、改这个键实际去第几层、在末尾加键、删键、一键恢复 MTR 楼层；改乱了按到对不上层的键只回提示、不发指令
- **1.11.2**：一台电梯可以挂**多块面板**（最多 4 块），每块独立调大小 / 位置 / 离墙 / 贴哪面墙；同一层可以同时摆右墙+正面两套盘
- **1.11.1**：删掉 1.1.0 留下的贴墙方块（废案），模组现在只保留「面板调校器」一个物品；贴墙位置增加**正面（对着门的墙）**选项；修「关门快关上时按长开门门会抽搐」——长开门原来有两套逻辑同时推倒计时，而且 YTE 的开门预测时间线还在反方向拽，现在只留一个驱动者、按下长开门先撤掉旧时间线，并用服务端倒计时平滑反向
- **1.11.0**：新增「面板调校器」物品——右键开设置界面调大小 / 上下 / 前后 / 离墙 cm / 贴哪侧墙，按电梯分别保存，Shift 右键恢复默认

> （注：部分内容由豆包 AI 生成）
>
> English
>
> MTR Car Operating Panel · mtr_floor_panel 1.11.7
This README was written by AI. It was casually recorded and organized by an AI assistant (Doubao) during development and updated with every change from 1.0.0 → 1.11.7; the code was also written by AI, while requirements, tradeoffs, and acceptance were decided by a human (that is, you). The document honestly notes "how far this has been verified"; places that have not actually been tested are marked as not tested.

A car operating panel (COP) modeled after a real elevator COP: a stainless-steel vertical panel + a black-background red seven-segment floor display (with travel direction arrows) + a column of floor buttons + four auxiliary buttons: Open Door / Close Door / Hold Open / Alarm Bell.

No need to place blocks. Stand inside an MTR elevator car and it is on the side wall, moving with the car; right-click a button to directly select a floor, no need to press Z to open that popup (this mod unbinds the Z key).

Minecraft 1.20.1, Forge 47.2.0 (47.x all work), MTR 4.0.5

The car, doors, shaft, and leveling are all still vanilla MTR; this mod only adds an interior wall operating panel + takes over floor selection, no need to replace MTR's jar

Optional: Yunzhu Transit Expansion (YTE, modid yte) — if installed, the three door buttons directly use its door control; it also works without it (see Section 2)

https://xn--2qqy7hz8s65qqf2a.png/

1. Operating Panel
Position: default +X side wall (right wall), near the door end; the panel face is 20 cm from the side wall, and the bottom of the panel is 0.78 blocks above the ground; all four items can be changed with the tuner, and it can also be mounted on the left wall or the front (the wall facing the door)

Size: within 8 floors it is a narrow panel 0.30 blocks wide (real COP proportions); above 8 floors it widens horizontally by columns (2 columns ≈ 0.46, 3 columns ≈ 0.61, 4 columns ≈ 0.76, 5 columns ≈ 0.91 blocks…), all floors are always shown on one screen, no scrolling

Appearance: a complete base plate + a thin border + octagonal buttons, with no extra decorative patterns (brushed vertical stripes were removed starting in 1.9.0)

Floor display: black background with red seven-segment digits showing the current floor; while the elevator is moving, red ↑ / ↓ arrows appear to the left of the floor display, and the arrows disappear 1.2 seconds after stopping

Floor buttons: vertically arranged per column, floor 1 at the bottom; above 8 floors they automatically split into multiple columns; numbers are white; they only light orange after being pressed, and automatically turn off on arrival (replicating real elevator floor registration, not "whichever floor it reaches lights up")

Duplicate registration prevention: after the same floor has been pressed, the light stays on; pressing it again will not send a duplicate command (it only returns one line, "Already registered; wait for it to arrive first"); you must wait until the car actually reaches that floor and the light turns off before pressing it again

Auxiliary buttons (2×2, below the floor columns):

Top left: Hold Open — when the door is closed, pressing it first opens the door; once fully open, it stays open and no longer closes by itself; press Close to close it

Top right: Alarm Bell (bell)

Bottom left: Open Door — if pressed while the door is closing, it reverses back open (just like a real elevator, without frame skipping)

Bottom right: Close Door — the door starts closing immediately; once fully closed, the elevator can move

Right-clicking any button returns one line of result in the action bar ("Open door (YTE door control)", "Pressed floor N", etc.).

The built-in MTR prompt in the car ("Press … to select floor", which displays as "Press unspecified to select floor" after the Z key is unbound) has been cleared by this mod: it is a message that MTR MainRenderer sends to the action bar every frame, and does not go through resource pack language files, so during the render stage we detect this sentence and reset the action bar display timer to zero. Players' own action bar messages have different content and will not be mistakenly cleared.

1.1 Panel Tuner (new in 1.11.0)
New item Panel Tuner (mtr_floor_panel:panel_wrench, in the creative inventory on this mod's page). Standing inside the car, right-click it to open the settings UI. One elevator can have at most 4 panels; the UI uses "＋ Add another / － Delete this panel" to switch, and each panel independently configures the following items:

Item	Range	Default	Description
Panel size	50%–200%	100%	Overall uniform scaling (buttons, floor display, and spacing all change together)
Vertical position	-0.5 ~ +1.5 blocks	0	Panel bottom relative to ground is 0.78 blocks; move it down/up
Front/back position (along wall)	±0.6 blocks	0	Slide along the side wall inward/outward; changes whether it is near the door or deeper inside
Distance from car wall	0–60 cm	20 cm	Distance of the panel body from the side wall; set smaller to be flush with the wall
Which wall	Right wall / Left wall / Front (wall facing the door)	Right wall	Click to cycle; when mounted on the front, the panel face unfolds along the car width
Panel selection: the top row has "1·Right Wall / 2·Front …" buttons; click which one to edit; a newly added panel automatically picks a wall that is not yet occupied

Dragging takes effect immediately; the panel changes behind you; no need to exit and re-enter

The UI will not overflow the screen even at large GUI scale: the content area can be scrolled up/down with the mouse wheel, and the title and "Restore All Defaults / Done" are fixed at the top and bottom and do not scroll

"Restore defaults for this panel only" only resets the currently selected panel; other panels are unaffected; the bottom "Restore All Defaults" clears the whole elevator

Shift + right-click: restores this elevator's panel defaults in one go (20cm / 100% / right wall)

Settings are saved separately by elevator id (lift id) and only affect the panel you see locally (client-side rendering only); save file config/mtr_floor_panel-panelprefs.json

Different elevators and different car sizes are kept separate and will not mix

1.2 Floor Button Editing (new in 1.11.3)
The tuner UI now has "Edit floor buttons (N)"; click it to enter the button editing page. Buttons are configured per panel; first select the panel you want to edit above.

Change button face number: use the slider above to pick "which button", and change the text printed on it in the input box (1 → G, 2 → 2F, max 6 characters), then click "Apply Text"

Change which floor it goes to: the middle slider "Which floor this button goes to" separately adjusts the floor this button actually calls — the text and the floor can be set separately

Add button: add one at the bottom, defaulting to after the last floor

Delete button: delete the selected one; it only disappears from this panel, and the elevator's own floors do not change

Restore MTR floors: one-click return to the set automatically arranged by the elevator's real floors (the L-shaped button column still has the original flavor)

The first time you open the editing page, it automatically populates a set based on the elevator's existing floors; edit directly on top of it. After messing it up, pressing a button that does not map to a floor only returns one line, "This button is not mapped to an elevator floor", and will not send random commands to the elevator.

2. How Open/Close Doors Is Made Real (Key)
After digging into MTR 4.0.5's doors, we found: MTR elevator doors have no independent state; the door position is entirely calculated from a countdown field stoppingCoolDown in Lift (getDoorValue() splits 5700→0 into four segments: 5700~4100 opening, 4100~2100 fully open, 2100~500 closing, 500~0 fully closed). This field is an ordinary field in the core library, and it is synced to the client—whoever changes it, the door really moves.

The three door buttons in the Z UI in player screenshots ("Delayed Door Close / ◀▶ / ▶◀") are not built into MTR; they are mixed into LiftSelectionScreen by YTE. So the three door buttons now take exactly the same path as YTE:

First change the local copy of the elevator's countdown (the door immediately moves in front of you)

beginClientOpenPrediction (when the server sync packet brings back the old countdown, the door will not bounce back)

new PacketLiftDoorControl(liftId, OPEN / CLOSE / HOLD_OPEN) → sendPacketToServer

Sending only step 3 does not work: YTE's server OPEN branch requires "speed 0 and exactly stopped at a floor", otherwise the command is silently dropped—this is the reason for the early "close works, open has no response" issue.

Hold Open also has its own fallback layer: YTE's "Delayed Door Close" switch defaults to off (it can only be checked in the elevator configuration UI), and when it is off, its entire HOLD_OPEN path does not execute. So after pressing Hold Open, this mod itself pins the server + local countdown every 250 ms:

Current state	Target
Door position ≥ 0.98	Pin at 4100 (fully open range; the door will not close by itself)
Closing (countdown > 4100)	Pull it back and continue opening
Door fully closed (countdown ≤ 500)	Push to 5700 and open it again
It stays this way until you press Close Door. This also fixes "the first time entering the game, pressing Hold Open has no response; the second time it works" (just after entering the world, the door is fully closed; the old logic treated this state as "holding is meaningless" and discarded it).

Force end hold: press Close Door.

3. Installation
Put two jars in mods/:

MTR-forge-4.0.5+1.20.1.jar (original, unchanged)

mtr_floor_panel-1.9.5.jar (about 84 KB, no dependencies)

If YTE is installed, it automatically uses its door control packet; if not, it uses this mod's own queue implementation.

Multiplayer servers require the server to also install this mod (door commands use the built-in network packet mtr_floor_panel:door).

4. Diagnostics
After entering the game, run:

text
/mtrpanel diag
It prints the elevator id, client door position + countdown, YTE delayed door close switch=… holding=…, and server countdown (if it cannot be obtained, it shows "Cannot find this lift (reflection chain didn't work)").

Lines in the log starting with [mtr_floor_panel] are door control/render debug information; if there is a problem, send me that section.

5. Verification Status (Honest Version)
Actually tested and passed on your side:

In-car right-click floor selection, selection light on/off, duplicate registration prevention ✓

Open / Close / Hold Open (including pressing Hold Open the first time just after entering the world) ✓

Panel appearance: no brushed stripes, smooth position (no shaking while the car is moving), 20 cm from the wall ✓

Action bar "Press … to select floor" prompt has been cleared ✓

Multiple panels, front-mounted panel, pressing Hold Open while closing without twitching (1.11.1 / 1.11.2) ✓

1.11.3 button editing: compileJava / build pass, logic self-checked (button face text and real floor stored separately; out-of-range button only returns a prompt); the actual feel has not yet been run on your machine; if you change numbers and find something wrong, just say so.

Development-side verification: dev client + fake car rendering; real MTR Lift offline door timing (press Close during opening → first opens fully then closes; Hold Open stays 45 seconds without closing itself); network packet handshake Channel 'mtr_floor_panel:door' … ACCEPTED.

6. Source
mtr_floor_panel-1.11.7-src.zip

client/InCarPanel.java — find the car, panel geometry, rendering (panel body/seven-segment display/arrows/octagonal buttons/icons/text), position smoothing, selection lights, ray detection, button dispatch, Hold Open keeping

client/YteBridge.java — direct to YTE's PacketLiftDoorControl (three steps: local countdown + open prediction + send packet)

client/DoorControl.java — door timing constants + reflection to modify server stoppingCoolDown (Init.main → main.simulators → liftIdMap)

client/DoorQueue.java — door command queue when YTE is not installed

client/LiftSelectionPort.java — 1:1 port of the original LiftSelectionScreen floor selection logic

client/ActionBar.java — clear that MTR action bar prompt

client/MtrBridge.java — find elevator, read floors, send PressLift

client/ClientSetup.java — render stage, right-click interception, tick, unbind Z

client/PanelPrefs.java / PanelPrefsScreen.java — per-elevator panel list (max 4 panels) and tuner UI

client/FloorButtonsScreen.java — floor button editing page (change text / change floor / add or delete / restore default)

item/PanelWrenchItem.java — Panel Tuner item

client/PanelLayout.java — multi-column layout column/row calculation (100 floors still all on one screen, no scrolling)

ModNetwork.java — mtr_floor_panel:door packet, used for multiplayer server distribution

Build: ./gradlew build (JDK 17).

Version Changes (Recent)
1.9.0: Removed panel brushed vertical stripes; car coordinates smoothed every frame (55% convergence, snap directly if displacement > 1.2 blocks) to fix panel shaking while the car is moving

1.9.1 / 1.9.2: Cleared the "Press unspecified to select floor" action bar prompt in the car (actually took effect in 1.9.2; the 1.9.1 condition was written incorrectly)

1.9.2: Fixed Hold Open not responding the first time entering the game (when the door is fully closed, no longer discard the hold; changed to reopening the door)

1.9.3 / 1.9.4 / 1.9.5: Panel distance from wall 5 cm → 15 cm → 20 cm

1.11.7: Fixed "the floor display digits on the left-wall panel are reversed"—the left wall is viewed from the back of the whole panel, so horizontal coordinates need to be mirrored along the panel width; now digits/arrows/icons/button face text and click detection all use the same mirroring, and the left wall reads the same as the right wall

1.11.6: ① Fixed "newly added panels / newly added buttons show no text"—text rendering originally only faced one direction (right wall); when mounted on the left wall or front, the text face was away from the car and culled by backface culling; now it flips inward according to which wall it is mounted on; when button face text is empty, it falls back to displaying the floor number; ② panel shaking changed to continuous exponential follow + immediate teleport when over tolerance (deviation over 0.12 blocks directly resets, no longer "chasing for a while"; the convergence curve is frame-rate independent, avoiding high-FPS every-tick chase then stop then jump)

1.11.5: Removed extra explanatory text in the UI ("scroll wheel down", "click Apply Text after editing", etc.); the UI only has the title, controls, and scrollbar

1.11.4: Tuner UI changed to scrollable (no longer overflows the screen at large GUI scale; title/bottom buttons fixed), and fixed "panel still slightly shakes when the elevator is running"—originally followed tick data at 55% per frame; at high FPS every tick chase then stop, next tick jump again; changed to interpolating between "previous tick → current tick" using partialTick, aligned with the game camera's per-frame interpolation rhythm

1.11.3: Added "Edit floor buttons" in the tuner—each panel can separately change the button face number, change the actual floor this button goes to, add a button at the end, delete a button, and one-click restore MTR floors; if messed up, pressing a button that does not match a floor only returns a prompt and sends no command

1.11.2: One elevator can mount multiple panels (max 4), each independently adjusting size / position / distance from wall / which wall; the same floor can have both right-wall and front panels

1.11.1: Removed the wall-mounted block left from 1.1.0 (abandoned); the mod now only keeps one item, "Panel Tuner"; wall mounting adds the front (wall facing the door) option; fixed "pressing Hold Open when the door is almost closed makes the door twitch"—Hold Open originally had two logics pushing the countdown at the same time, and YTE's open prediction timeline was still pulling in the opposite direction; now only one driver remains, pressing Hold Open first removes the old timeline, and smoothly reverses using the server countdown

1.11.0: Added the "Panel Tuner" item—right-click to open the settings UI to adjust size / vertical / front-back / distance from wall in cm / which side wall; saved per elevator; Shift right-click restores defaults

(Note: Some content was generated by Doubao AI)

