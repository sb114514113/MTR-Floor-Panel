mtr_floor_panel 1.9.5 源码（可编译版）
=====================================

1) 需要 JDK 17。
2) 把 MTR 原版 jar（MTR-forge-4.0.5+1.20.1.jar）改名放到 libs/MTR.jar。
   build.gradle 里是 compileOnly files('libs/MTR.jar')，只用于编译期引用，不会打进产物。
3) 构建：
   Windows: gradlew.bat build
   macOS/Linux: ./gradlew build
   产物在 build/libs/mtr_floor_panel-1.9.5.jar

目录说明：
- src/main/java/com/pixel/mtrpanel/client/InCarPanel.java  轿厢操作盘的全部绘制与交互（最大一块）
- client/YteBridge.java     直通云竹拓展（YTE）的门控包
- client/DoorControl.java   门时序 + 反射改服务端 stoppingCoolDown
- client/DoorQueue.java     没装 YTE 时的门指令实现
- client/LiftSelectionPort.java  1:1 移植原版 Z 界面选层
- client/ActionBar.java     清掉 MTR 那行"按…选择楼层"动作栏提示
- block/FloorPanelBlock.java 1.1.0 遗留的贴墙方块（可选，不影响轿厢面板）

改常量的位置：
- 盘面离侧墙距离：InCarPanel.WALL_GAP（当前 0.20 = 20 cm）
- 盘底离地：InCarPanel.BASE_Y（0.78）
- 盘宽：InCarPanel.PLATE_W（0.30）
