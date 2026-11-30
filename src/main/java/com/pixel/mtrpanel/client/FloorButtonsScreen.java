package com.pixel.mtrpanel.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 楼层按钮编辑：改键面文字（比如把 1 改成 G）、在末尾加一个键、删掉选中的键。
 *
 * 每个键记两件事：实际去第几层（floor）、键上印什么（label）。
 * 删掉某个键只是把它从这块盘上去掉，电梯本身那层还在；加一个键默认接在最后一层后面。
 */
public final class FloorButtonsScreen extends Screen {

    private static String targetKey = "debug";
    private static int targetPanel = 0;

    private PanelPrefs.Panel panel;
    private List<PanelPrefs.BtnDef> list;
    private int selected;
    private EditBox labelBox;

    private FloorButtonsScreen() {
        super(Component.literal("楼层按钮"));
    }

    public static void open(String key, int panelIndex) {
        targetKey = key;
        targetPanel = panelIndex;
        net.minecraft.client.Minecraft.getInstance().setScreen(new FloorButtonsScreen());
    }

    /** 没自定义过就先按 MTR 的楼层铺一份出来，方便直接在上面改。 */
    private void ensureList() {
        panel = PanelPrefs.get(targetKey).get(Math.max(0, Math.min(PanelPrefs.get(targetKey).size() - 1, targetPanel)));
        if (panel.buttons == null) {
            final List<PanelPrefs.BtnDef> built = new ArrayList<>();
            final LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
            final int floors = liftFloorCount(player);
            for (int i = 0; i < floors; i++) {
                built.add(new PanelPrefs.BtnDef(i, String.valueOf(i + 1)));
            }
            panel.buttons = built;
        }
        list = panel.buttons;
    }

    private static int liftFloorCount(LocalPlayer player) {
        try {
            if (player == null) {
                return 0;
            }
            final InCarPanel.Car car = InCarPanel.findCar(player);
            return car == null ? 0 : car.labels().size();
        } catch (Throwable ignored) {
            return 0;
        }
    }

    @Override
    protected void init() {
        ensureList();
        if (list.isEmpty()) {
            list.add(new PanelPrefs.BtnDef(0, "1"));
        }
        selected = Math.max(0, Math.min(list.size() - 1, selected));

        final int cx = this.width / 2;
        final int w = Math.min(240, this.width - 40);
        final int h = 20;
        final int top = 30;
        final int floors = Math.max(1, liftFloorCount(net.minecraft.client.Minecraft.getInstance().player));

        final Slider picker = new Slider(cx - w / 2, top, w, h, 0.0);
        picker.setup("选第几个键（共 " + list.size() + " 个）", 0, Math.max(1, list.size() - 1),
                list.size() <= 1 ? 0.0 : (double) selected / (list.size() - 1),
                v -> {
                    selected = (int) Math.round(v);
                    PanelPrefs.markDirty();
                },
                v -> String.format("%d", (int) Math.round(v) + 1));
        addRenderableWidget(picker);

        final Slider floorPicker = new Slider(cx - w / 2, top + 24, w, h, 0.0);
        floorPicker.setup("这个键去第几层", 0, floors - 1,
                floors <= 1 ? 0.0 : (double) list.get(selected).floor / (floors - 1),
                v -> {
                    list.get(selected).floor = (int) Math.round(v);
                    PanelPrefs.markDirty();
                },
                v -> String.format("%d", (int) Math.round(v) + 1));
        addRenderableWidget(floorPicker);

        labelBox = new EditBox(this.font, cx - w / 2, top + 50, w, h, Component.literal("键面文字"));
        labelBox.setMaxLength(6);
        labelBox.setValue(list.get(selected).label);
        addRenderableWidget(labelBox);

        addRenderableWidget(Button.builder(Component.literal("应用文字"), b -> {
            list.get(selected).label = labelBox.getValue().trim();
            PanelPrefs.markDirty();
            rebuildKeepingIndex();
        }).bounds(cx - w / 2, top + 74, 240, h).build());

        addRenderableWidget(Button.builder(Component.literal("＋ 在末尾加一个键"), b -> {
            final String text = labelBox.getValue().trim();
            list.add(new PanelPrefs.BtnDef(list.size(), text.isEmpty() ? String.valueOf(list.size() + 1) : text));
            selected = list.size() - 1;
            PanelPrefs.markDirty();
            rebuildKeepingIndex();
        }).bounds(cx - w / 2, top + 98, 240, h).build());

        addRenderableWidget(Button.builder(Component.literal("－ 删掉这个键"), b -> {
            if (list.size() > 1) {
                list.remove(selected);
                selected = Math.max(0, selected - 1);
                PanelPrefs.markDirty();
            }
            rebuildKeepingIndex();
        }).bounds(cx - w / 2, top + 122, 118, h).build());
        addRenderableWidget(Button.builder(Component.literal("恢复 MTR 楼层"), b -> {
            panel.buttons = null;
            PanelPrefs.markDirty();
            ensureList();
            selected = 0;
            rebuildKeepingIndex();
        }).bounds(cx - w / 2 + 122, top + 122, 118, h).build());

        addRenderableWidget(Button.builder(Component.literal("完成"), b -> onClose())
                .bounds(cx - w / 2, top + 146, 240, h).build());
    }

    private void rebuildKeepingIndex() {
        this.clearWidgets();
        this.init();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, "楼层按钮（一块盘一套）", this.width / 2, 12, 0xFFFFFF);
        if (list != null && !list.isEmpty()) {
            final PanelPrefs.BtnDef def = list.get(Math.max(0, Math.min(list.size() - 1, selected)));
            graphics.drawCenteredString(this.font, "这个键 → 电梯第 " + (def.floor + 1) + " 层",
                    this.width / 2, 194, 0xCCCCCC);
        }
    }

    @Override
    public void onClose() {
        PanelPrefs.markDirty();
        PanelPrefs.save();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static final class Slider extends AbstractSliderButton {
        private String label = "";
        private double min;
        private double max = 1.0;
        private java.util.function.DoubleConsumer apply;
        private java.util.function.DoubleFunction<String> fmt = v -> "";

        Slider(int x, int y, int w, int h, double value) {
            super(x, y, w, h, Component.empty(), value);
        }

        void setup(String label, double min, double max, double norm,
                   java.util.function.DoubleConsumer apply,
                   java.util.function.DoubleFunction<String> fmt) {
            this.label = label;
            this.min = min;
            this.max = max;
            this.apply = apply;
            this.fmt = fmt;
            this.value = Math.max(0.0, Math.min(1.0, norm));
            this.updateMessage();
        }

        @Override
        protected void updateMessage() {
            if (label == null) {
                return;
            }
            setMessage(Component.literal(label + "：" + fmt.apply(min + value * (max - min))));
        }

        @Override
        protected void applyValue() {
            if (apply != null) {
                apply.accept(min + value * (max - min));
            }
        }
    }
}
