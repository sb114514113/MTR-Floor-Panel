package com.pixel.mtrpanel.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/**
 * 操作盘调校界面：这台电梯可以挂多块盘（最多 4 块），每块单独调
 * 大小 / 上下 / 前后 / 离墙厘米 / 贴哪面墙，拖一下立刻生效。
 */
public final class PanelPrefsScreen extends Screen {

    private static String targetKey = "debug";

    private List<PanelPrefs.Panel> panels;
    private int selected;
    private int scrollY;
    private int scrollRange;
    private int contentH;

    private PanelPrefsScreen() {
        super(Component.literal("操作盘调校"));
    }

    public static void open(String key) {
        targetKey = key;
        net.minecraft.client.Minecraft.getInstance().setScreen(new PanelPrefsScreen());
    }

    private PanelPrefs.Panel sel() {
        return panels.get(Math.max(0, Math.min(panels.size() - 1, selected)));
    }

    private int countOf(PanelPrefs.Panel panel) {
        try {
            final InCarPanel.Car car = InCarPanel.findCar(net.minecraft.client.Minecraft.getInstance().player);
            return car == null ? 0 : InCarPanel.countOf(car, panel);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private String where(int mount) {
        return switch (mount) {
            case 1 -> "左墙";
            case 2 -> "正面";
            default -> "右墙";
        };
    }

    @Override
    protected void init() {
        panels = PanelPrefs.get(targetKey);
        if (selected >= panels.size()) {
            selected = panels.size() - 1;
        }
        if (selected < 0) {
            selected = 0;
        }
        final int cx = this.width / 2;
        final int w = Math.min(240, this.width - 40);
        final int h = 20;
        final int step = 24;
        final int contentTop = 34;
        final int footerY = this.height - 28;

        // 内容总高（虚拟坐标），超出可视区就滚动
        contentH = step * 9 + 2;
        scrollRange = Math.max(0, contentH - Math.max(0, footerY - 8 - contentTop));
        scrollY = Math.max(0, Math.min(scrollRange, scrollY));
        final int top = contentTop - scrollY;

        // 第 1 行：面板选择
        final int tabW = Math.min(58, (w - 12) / Math.max(1, panels.size()));
        for (int i = 0; i < panels.size(); i++) {
            final int index = i;
            final String text = (i == selected ? "▶" : "") + (i + 1) + "·" + where(panels.get(i).mount);
            addRenderableWidget(Button.builder(Component.literal(text), b -> {
                selected = index;
                rebuild();
            }).bounds(cx - (panels.size() * (tabW + 4) - 4) / 2 + i * (tabW + 4), top, tabW, h).build());
        }

        // 第 2 行：加 / 删
        addRenderableWidget(Button.builder(Component.literal("＋ 再加一块"), b -> {
            if (PanelPrefs.add(targetKey)) {
                selected = PanelPrefs.get(targetKey).size() - 1;
            }
            rebuild();
        }).bounds(cx - w / 2, top + step, w / 2 - 2, h).build());
        addRenderableWidget(Button.builder(Component.literal("－ 删掉这块"), b -> {
            PanelPrefs.remove(targetKey, selected);
            if (selected > 0) {
                selected--;
            }
            rebuild();
        }).bounds(cx + 2, top + step, w / 2 - 2, h).build());

        // 滑块
        addRenderableWidget(slider(cx - w / 2, top + step * 2, w, h, "面板大小",
                0.5, 2.0, sel().scale,
                v -> {
                    sel().scale = v;
                    PanelPrefs.markDirty();
                }, v -> String.format("%.0f%%", v * 100)));
        addRenderableWidget(slider(cx - w / 2, top + step * 3, w, h, "上下位置",
                -0.5, 1.5, sel().offY,
                v -> {
                    sel().offY = v;
                    PanelPrefs.markDirty();
                }, v -> String.format("%+.2f 格", v)));
        addRenderableWidget(slider(cx - w / 2, top + step * 4, w, h, "前后位置（沿墙）",
                -1.0, 1.0, sel().offZ,
                v -> {
                    sel().offZ = v;
                    PanelPrefs.markDirty();
                }, v -> String.format("%+.2f 格", v)));
        addRenderableWidget(slider(cx - w / 2, top + step * 5, w, h, "离轿厢壁",
                0.0, 60.0, sel().gapCm,
                v -> {
                    sel().gapCm = v;
                    PanelPrefs.markDirty();
                }, v -> String.format("%.0f cm", v)));

        addRenderableWidget(Button.builder(Component.literal("贴在：" + where(sel().mount) + "（点一下换）"), b -> {
            sel().mount = (sel().mount + 1) % 3;
            PanelPrefs.markDirty();
            rebuild();
        }).bounds(cx - w / 2, top + step * 6, w, h).build());

        addRenderableWidget(Button.builder(Component.literal("编辑楼层按钮（" + countOf(sel()) + " 个）"), b ->
                FloorButtonsScreen.open(targetKey, selected)
        ).bounds(cx - w / 2, top + step * 7, w, h).build());

        addRenderableWidget(Button.builder(Component.literal("仅这块盘恢复默认"), b -> {
            sel().reset();
            PanelPrefs.markDirty();
            rebuild();
        }).bounds(cx - w / 2, top + step * 8, w, h).build());

        // 固定在底部的两个按钮
        addRenderableWidget(Button.builder(Component.literal("全部恢复默认"), b -> {
            PanelPrefs.reset(targetKey);
            panels = PanelPrefs.get(targetKey);
            selected = 0;
            rebuild();
        }).bounds(cx - w / 2, footerY, w / 2 - 2, h).build());
        addRenderableWidget(Button.builder(Component.literal("完成"), b -> onClose())
                .bounds(cx + 2, footerY, w / 2 - 2, h).build());
    }

    private void rebuild() {
        this.clearWidgets();
        this.init();
    }

    private Slider slider(int x, int y, int w, int h, String label, double min, double max, double current,
                          DoubleConsumer apply, DoubleFunction<String> fmt) {
        final Slider slider = new Slider(x, y, w, h, 0.0);
        slider.setup(label, min, max, (current - min) / (max - min), apply, fmt);
        return slider;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        final int footerY = this.height - 28;
        graphics.enableScissor(0, 30, this.width, footerY - 4);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.disableScissor();
        graphics.drawCenteredString(this.font, "操作盘调校（最多 4 块盘）", this.width / 2, 12, 0xFFFFFF);
        drawScrollbar(graphics, footerY);

    }

    private void drawScrollbar(GuiGraphics graphics, int footerY) {
        if (scrollRange <= 0) {
            return;
        }
        final int x = this.width / 2 + Math.min(240, this.width - 40) / 2 + 6;
        final int top = 30;
        final int bottom = footerY - 4;
        final int trackH = bottom - top;
        final int thumbH = Math.max(16, (int) ((double) trackH * trackH / (trackH + scrollRange)));
        final int thumbY = top + (int) ((double) (trackH - thumbH) * scrollY / scrollRange);
        graphics.fill(x, top, x + 4, bottom, 0x40000000);
        graphics.fill(x, thumbY, x + 4, thumbY + thumbH, 0xFF00E0C8);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (scrollRange > 0) {
            scrollY = (int) Math.max(0, Math.min((double) scrollRange, scrollY - delta * 28.0));
            rebuild();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public void onClose() {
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
        private DoubleConsumer apply;
        private DoubleFunction<String> fmt = v -> "";

        Slider(int x, int y, int w, int h, double value) {
            super(x, y, w, h, Component.empty(), value);
        }

        void setup(String label, double min, double max, double norm, DoubleConsumer apply,
                   DoubleFunction<String> fmt) {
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
