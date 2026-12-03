package com.pixel.mtrpanel.client;

import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PanelPrefsScreen extends Screen {
   private static String targetKey = "debug";
   private List<PanelPrefs.Panel> panels;
   private int selected;
   private int scrollY;
   private int scrollRange;
   private int contentH;

   private PanelPrefsScreen() {
      super(Component.literal("\u64cd\u4f5c\u76d8\u8c03\u6821"));
   }

   public static void open(String key) {
      targetKey = key;
      Minecraft.getInstance().setScreen(new PanelPrefsScreen());
   }

   private PanelPrefs.Panel sel() {
      return this.panels.get(Math.max(0, Math.min(this.panels.size() - 1, this.selected)));
   }

   private int countOf(PanelPrefs.Panel panel) {
      try {
         InCarPanel.Car car = InCarPanel.findCar(Minecraft.getInstance().player);
         return car == null ? 0 : InCarPanel.countOf(car, panel);
      } catch (Throwable var3) {
         return 0;
      }
   }

   private String where(int mount) {
      return switch (mount) {
         case 1 -> "\u5de6\u5899";
         case 2 -> "\u6b63\u9762";
         case 3 -> "\u80cc\u9762";
         default -> "\u53f3\u5899";
      };
   }

   protected void init() {
      this.panels = PanelPrefs.get(targetKey);
      if (this.selected >= this.panels.size()) {
         this.selected = this.panels.size() - 1;
      }

      if (this.selected < 0) {
         this.selected = 0;
      }

      int cx = this.width / 2;
      int w = Math.min(240, this.width - 40);
      int h = 20;
      int step = 24;
      int contentTop = 34;
      int footerY = this.height - 28;
      this.contentH = 218;
      this.scrollRange = Math.max(0, this.contentH - Math.max(0, footerY - 8 - 34));
      this.scrollY = Math.max(0, Math.min(this.scrollRange, this.scrollY));
      int top = 34 - this.scrollY;
      int tabW = Math.min(58, (w - 12) / Math.max(1, this.panels.size()));

      for (int i = 0; i < this.panels.size(); i++) {
         int index = i;
         String text = (i == this.selected ? "\u25b6" : "") + (i + 1) + "\u00b7" + this.where(this.panels.get(i).mount);
         this.addRenderableWidget(Button.builder(Component.literal(text), b -> {
            this.selected = index;
            this.rebuild();
         }).bounds(cx - (this.panels.size() * (tabW + 4) - 4) / 2 + i * (tabW + 4), top, tabW, 20).build());
      }

      this.addRenderableWidget(Button.builder(Component.literal("\uff0b \u518d\u52a0\u4e00\u5757"), b -> {
         if (PanelPrefs.add(targetKey)) {
            this.selected = PanelPrefs.get(targetKey).size() - 1;
         }

         this.rebuild();
      }).bounds(cx - w / 2, top + 24, w / 2 - 2, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("\uff0d \u5220\u6389\u8fd9\u5757"), b -> {
         PanelPrefs.remove(targetKey, this.selected);
         if (this.selected > 0) {
            this.selected--;
         }

         this.rebuild();
      }).bounds(cx + 2, top + 24, w / 2 - 2, 20).build());
      this.addRenderableWidget(this.slider(cx - w / 2, top + 48, w, 20, "\u9762\u677f\u5927\u5c0f", 0.5, 2.0, this.sel().scale, v -> {
         this.sel().scale = v;
         PanelPrefs.markDirty();
      }, v -> String.format("%.0f%%", v * 100.0)));
      this.addRenderableWidget(this.slider(cx - w / 2, top + 72, w, 20, "\u4e0a\u4e0b\u4f4d\u7f6e", -0.5, 1.5, this.sel().offY, v -> {
         this.sel().offY = v;
         PanelPrefs.markDirty();
      }, v -> String.format("%+.2f \u683c", v)));
      this.addRenderableWidget(this.slider(cx - w / 2, top + 96, w, 20, "\u524d\u540e\u4f4d\u7f6e\uff08\u6cbf\u5899\uff09", -1.0, 1.0, this.sel().offZ, v -> {
         this.sel().offZ = v;
         PanelPrefs.markDirty();
      }, v -> String.format("%+.2f \u683c", v)));
      this.addRenderableWidget(this.slider(cx - w / 2, top + 120, w, 20, "\u79bb\u8f7f\u53a2\u58c1", 0.0, 60.0, this.sel().gapCm, v -> {
         this.sel().gapCm = v;
         PanelPrefs.markDirty();
      }, v -> String.format("%.0f cm", v)));
      this.addRenderableWidget(Button.builder(Component.literal("\u8d34\u5728\uff1a" + this.where(this.sel().mount) + "\uff08\u70b9\u4e00\u4e0b\u6362\uff09"), b -> {
         this.sel().mount = (this.sel().mount + 1) % 4;
         PanelPrefs.markDirty();
         this.rebuild();
      }).bounds(cx - w / 2, top + 144, w, 20).build());
      this.addRenderableWidget(
         Button.builder(
               Component.literal("\u7f16\u8f91\u697c\u5c42\u6309\u94ae\uff08" + this.countOf(this.sel()) + " \u4e2a\uff09"),
               b -> FloorButtonsScreen.open(targetKey, this.selected)
            )
            .bounds(cx - w / 2, top + 168, w, 20)
            .build()
      );
      this.addRenderableWidget(Button.builder(Component.literal("\u4ec5\u8fd9\u5757\u76d8\u6062\u590d\u9ed8\u8ba4"), b -> {
         this.sel().reset();
         PanelPrefs.markDirty();
         this.rebuild();
      }).bounds(cx - w / 2, top + 192, w, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("\u5168\u90e8\u6062\u590d\u9ed8\u8ba4"), b -> {
         PanelPrefs.reset(targetKey);
         this.panels = PanelPrefs.get(targetKey);
         this.selected = 0;
         this.rebuild();
      }).bounds(cx - w / 2, footerY, w / 2 - 2, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("\u5b8c\u6210"), b -> this.onClose()).bounds(cx + 2, footerY, w / 2 - 2, 20).build());
   }

   private void rebuild() {
      this.clearWidgets();
      this.init();
   }

   private PanelPrefsScreen.Slider slider(
      int x, int y, int w, int h, String label, double min, double max, double current, DoubleConsumer apply, DoubleFunction<String> fmt
   ) {
      PanelPrefsScreen.Slider slider = new PanelPrefsScreen.Slider(x, y, w, h, 0.0);
      slider.setup(label, min, max, (current - min) / (max - min), apply, fmt);
      return slider;
   }

   public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      this.renderBackground(graphics);
      int footerY = this.height - 28;
      graphics.enableScissor(0, 30, this.width, footerY - 4);
      super.render(graphics, mouseX, mouseY, partialTick);
      graphics.disableScissor();
      graphics.drawCenteredString(this.font, "\u64cd\u4f5c\u76d8\u8c03\u6821\uff08\u6700\u591a 4 \u5757\u76d8\uff09", this.width / 2, 12, 16777215);
      this.drawScrollbar(graphics, footerY);
   }

   private void drawScrollbar(GuiGraphics graphics, int footerY) {
      if (this.scrollRange > 0) {
         int x = this.width / 2 + Math.min(240, this.width - 40) / 2 + 6;
         int top = 30;
         int bottom = footerY - 4;
         int trackH = bottom - 30;
         int thumbH = Math.max(16, (int)((double)trackH * (double)trackH / (double)(trackH + this.scrollRange)));
         int thumbY = 30 + (int)((double)(trackH - thumbH) * (double)this.scrollY / (double)this.scrollRange);
         graphics.fill(x, 30, x + 4, bottom, 1073741824);
         graphics.fill(x, thumbY, x + 4, thumbY + thumbH, -16719672);
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
      if (this.scrollRange > 0) {
         this.scrollY = (int)Math.max(0.0, Math.min((double)this.scrollRange, (double)this.scrollY - delta * 28.0));
         this.rebuild();
         return true;
      } else {
         return super.mouseScrolled(mouseX, mouseY, delta);
      }
   }

   public void onClose() {
      PanelPrefs.save();
      super.onClose();
   }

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

      void setup(String label, double min, double max, double norm, DoubleConsumer apply, DoubleFunction<String> fmt) {
         this.label = label;
         this.min = min;
         this.max = max;
         this.apply = apply;
         this.fmt = fmt;
         this.value = Math.max(0.0, Math.min(1.0, norm));
         this.updateMessage();
      }

      protected void updateMessage() {
         if (this.label != null) {
            this.setMessage(Component.literal(this.label + "\uff1a" + this.fmt.apply(this.min + this.value * (this.max - this.min))));
         }
      }

      protected void applyValue() {
         if (this.apply != null) {
            this.apply.accept(this.min + this.value * (this.max - this.min));
         }
      }
   }
}
