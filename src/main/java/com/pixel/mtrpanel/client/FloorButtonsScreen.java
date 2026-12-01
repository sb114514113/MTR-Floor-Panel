package com.pixel.mtrpanel.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

public final class FloorButtonsScreen extends Screen {
   private static String targetKey = "debug";
   private static int targetPanel = 0;
   private PanelPrefs.Panel panel;
   private List<PanelPrefs.BtnDef> list;
   private int selected;
   private EditBox labelBox;

   private FloorButtonsScreen() {
      super(Component.literal("\u697c\u5c42\u6309\u94ae"));
   }

   public static void open(String key, int panelIndex) {
      targetKey = key;
      targetPanel = panelIndex;
      Minecraft.getInstance().setScreen(new FloorButtonsScreen());
   }

   private void ensureList() {
      this.panel = PanelPrefs.get(targetKey).get(Math.max(0, Math.min(PanelPrefs.get(targetKey).size() - 1, targetPanel)));
      if (this.panel.buttons == null) {
         List<PanelPrefs.BtnDef> built = new ArrayList<>();
         LocalPlayer player = Minecraft.getInstance().player;
         int floors = liftFloorCount(player);

         for (int i = 0; i < floors; i++) {
            built.add(new PanelPrefs.BtnDef(i, String.valueOf(i + 1)));
         }

         this.panel.buttons = built;
      }

      this.list = this.panel.buttons;
   }

   private static int liftFloorCount(LocalPlayer player) {
      try {
         if (player == null) {
            return 0;
         } else {
            InCarPanel.Car car = InCarPanel.findCar(player);
            return car == null ? 0 : car.labels().size();
         }
      } catch (Throwable var2) {
         return 0;
      }
   }

   protected void init() {
      this.ensureList();
      if (this.list.isEmpty()) {
         this.list.add(new PanelPrefs.BtnDef(0, "1"));
      }

      this.selected = Math.max(0, Math.min(this.list.size() - 1, this.selected));
      int cx = this.width / 2;
      int w = Math.min(240, this.width - 40);
      int h = 20;
      int top = 30;
      int floors = Math.max(1, liftFloorCount(Minecraft.getInstance().player));
      FloorButtonsScreen.Slider picker = new FloorButtonsScreen.Slider(cx - w / 2, 30, w, 20, 0.0);
      picker.setup(
         "\u9009\u7b2c\u51e0\u4e2a\u952e\uff08\u5171 " + this.list.size() + " \u4e2a\uff09",
         0.0,
         (double)Math.max(1, this.list.size() - 1),
         this.list.size() <= 1 ? 0.0 : (double)this.selected / (double)(this.list.size() - 1),
         v -> {
            this.selected = (int)Math.round(v);
            PanelPrefs.markDirty();
         },
         v -> String.format("%d", (int)Math.round(v) + 1)
      );
      this.addRenderableWidget(picker);
      FloorButtonsScreen.Slider floorPicker = new FloorButtonsScreen.Slider(cx - w / 2, 54, w, 20, 0.0);
      floorPicker.setup(
         "\u8fd9\u4e2a\u952e\u53bb\u7b2c\u51e0\u5c42",
         0.0,
         (double)(floors - 1),
         floors <= 1 ? 0.0 : (double)this.list.get(this.selected).floor / (double)(floors - 1),
         v -> {
            this.list.get(this.selected).floor = (int)Math.round(v);
            PanelPrefs.markDirty();
         },
         v -> String.format("%d", (int)Math.round(v) + 1)
      );
      this.addRenderableWidget(floorPicker);
      this.labelBox = new EditBox(this.font, cx - w / 2, 80, w, 20, Component.literal("\u952e\u9762\u6587\u5b57"));
      this.labelBox.setMaxLength(6);
      this.labelBox.setValue(this.list.get(this.selected).label);
      this.addRenderableWidget(this.labelBox);
      this.addRenderableWidget(Button.builder(Component.literal("\u5e94\u7528\u6587\u5b57"), b -> {
         this.list.get(this.selected).label = this.labelBox.getValue().trim();
         PanelPrefs.markDirty();
         this.rebuildKeepingIndex();
      }).bounds(cx - w / 2, 104, 240, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("\uff0b \u5728\u672b\u5c3e\u52a0\u4e00\u4e2a\u952e"), b -> {
         String text = this.labelBox.getValue().trim();
         this.list.add(new PanelPrefs.BtnDef(this.list.size(), text.isEmpty() ? String.valueOf(this.list.size() + 1) : text));
         this.selected = this.list.size() - 1;
         PanelPrefs.markDirty();
         this.rebuildKeepingIndex();
      }).bounds(cx - w / 2, 128, 240, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("\uff0d \u5220\u6389\u8fd9\u4e2a\u952e"), b -> {
         if (this.list.size() > 1) {
            this.list.remove(this.selected);
            this.selected = Math.max(0, this.selected - 1);
            PanelPrefs.markDirty();
         }

         this.rebuildKeepingIndex();
      }).bounds(cx - w / 2, 152, 118, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("\u6062\u590d MTR \u697c\u5c42"), b -> {
         this.panel.buttons = null;
         PanelPrefs.markDirty();
         this.ensureList();
         this.selected = 0;
         this.rebuildKeepingIndex();
      }).bounds(cx - w / 2 + 122, 152, 118, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("\u5b8c\u6210"), b -> this.onClose()).bounds(cx - w / 2, 176, 240, 20).build());
   }

   private void rebuildKeepingIndex() {
      this.clearWidgets();
      this.init();
   }

   public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      this.renderBackground(graphics);
      super.render(graphics, mouseX, mouseY, partialTick);
      graphics.drawCenteredString(this.font, "\u697c\u5c42\u6309\u94ae\uff08\u4e00\u5757\u76d8\u4e00\u5957\uff09", this.width / 2, 12, 16777215);
      if (this.list != null && !this.list.isEmpty()) {
         PanelPrefs.BtnDef def = this.list.get(Math.max(0, Math.min(this.list.size() - 1, this.selected)));
         graphics.drawCenteredString(this.font, "\u8fd9\u4e2a\u952e \u2192 \u7535\u68af\u7b2c " + (def.floor + 1) + " \u5c42", this.width / 2, 194, 13421772);
      }
   }

   public void onClose() {
      PanelPrefs.markDirty();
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
