package com.pixel.mtrpanel.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.pixel.mtrpanel.MtrPanelMod;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraftforge.fml.loading.FMLPaths;

public final class PanelPrefs {
   public static final int MAX_PANELS = 4;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static Map<String, List<PanelPrefs.Panel>> map;
   private static boolean dirty;

   private PanelPrefs() {
   }

   private static Path file() {
      return FMLPaths.CONFIGDIR.get().resolve("mtr_floor_panel-panelprefs.json");
   }

   private static void load() {
      if (map == null) {
         map = new LinkedHashMap<>();

         try {
            Path path = file();
            if (Files.exists(path)) {
               try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                  JsonObject root = (JsonObject)GSON.fromJson(reader, JsonObject.class);
                  if (root != null) {
                     root.entrySet().forEach(entry -> map.put((String)entry.getKey(), parse((JsonElement)entry.getValue())));
                  }
               }
            }
         } catch (Throwable var6) {
            MtrPanelMod.LOGGER.warn("[mtr_floor_panel] \u8bfb\u53d6\u9762\u677f\u8bbe\u7f6e\u5931\u8d25", var6);
         }
      }
   }

   private static List<PanelPrefs.Panel> parse(JsonElement element) {
      List<PanelPrefs.Panel> panels = new ArrayList<>();

      try {
         if (element != null && element.isJsonArray()) {
            for (JsonElement item : element.getAsJsonArray()) {
               panels.add((PanelPrefs.Panel)GSON.fromJson(item, PanelPrefs.Panel.class));
            }
         } else if (element != null && element.isJsonObject()) {
            panels.add((PanelPrefs.Panel)GSON.fromJson(element, PanelPrefs.Panel.class));
         }
      } catch (Throwable var4) {
      }

      panels.removeIf(Objects::isNull);
      if (panels.isEmpty()) {
         panels.add(new PanelPrefs.Panel());
      }

      while (panels.size() > 4) {
         panels.remove(panels.size() - 1);
      }

      panels.forEach(PanelPrefs.Panel::clamp);
      return panels;
   }

   public static List<PanelPrefs.Panel> get(String key) {
      load();
      List<PanelPrefs.Panel> panels = map.get(key);
      if (panels == null || panels.isEmpty()) {
         panels = new ArrayList<>();
         panels.add(new PanelPrefs.Panel());
         map.put(key, panels);
      }

      while (panels.size() > 4) {
         panels.remove(panels.size() - 1);
      }

      return panels;
   }

   public static boolean add(String key) {
      List<PanelPrefs.Panel> panels = get(key);
      if (panels.size() >= 4) {
         return false;
      } else {
         PanelPrefs.Panel panel = new PanelPrefs.Panel();
         boolean[] used = new boolean[3];
         panels.forEach(p -> used[Math.max(0, Math.min(2, p.mount))] = true);

         for (int i = 0; i < 3; i++) {
            if (!used[i]) {
               panel.mount = i;
               break;
            }
         }

         panels.add(panel);
         dirty = true;
         return true;
      }
   }

   public static boolean remove(String key, int index) {
      List<PanelPrefs.Panel> panels = get(key);
      if (panels.size() > 1 && index >= 0 && index < panels.size()) {
         panels.remove(index);
         dirty = true;
         return true;
      } else {
         return false;
      }
   }

   public static void reset(String key) {
      load();
      List<PanelPrefs.Panel> panels = new ArrayList<>();
      panels.add(new PanelPrefs.Panel());
      map.put(key, panels);
      dirty = true;
   }

   public static void markDirty() {
      dirty = true;
   }

   public static void save() {
      load();
      if (dirty) {
         try {
            Path path = file();
            Files.createDirectories(path.getParent());

            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
               GSON.toJson(map, writer);
            }

            dirty = false;
         } catch (Throwable var6) {
            MtrPanelMod.LOGGER.warn("[mtr_floor_panel] \u4fdd\u5b58\u9762\u677f\u8bbe\u7f6e\u5931\u8d25", var6);
         }
      }
   }

   public static final class BtnDef {
      public int floor;
      public String label = "1";

      public BtnDef() {
      }

      public BtnDef(int floor, String label) {
         this.floor = floor;
         this.label = label;
      }

      public PanelPrefs.BtnDef copy() {
         return new PanelPrefs.BtnDef(this.floor, this.label);
      }
   }

   public static final class Panel {
      public double gapCm = 20.0;
      public double scale = 1.0;
      public double offZ = 0.0;
      public double offY = 0.0;
      public int mount = 0;
      public List<PanelPrefs.BtnDef> buttons;

      public Panel() {
      }

      public PanelPrefs.Panel copy() {
         PanelPrefs.Panel p = new PanelPrefs.Panel();
         p.gapCm = this.gapCm;
         p.scale = this.scale;
         p.offZ = this.offZ;
         p.offY = this.offY;
         p.mount = this.mount;
         if (this.buttons != null) {
            p.buttons = new ArrayList<>();
            this.buttons.forEach(b -> p.buttons.add(b.copy()));
         }

         return p;
      }

      public void reset() {
         this.gapCm = 20.0;
         this.scale = 1.0;
         this.offZ = 0.0;
         this.offY = 0.0;
         this.mount = 0;
         this.buttons = null;
      }

      public void clamp() {
         this.gapCm = Math.max(0.0, Math.min(60.0, this.gapCm));
         this.scale = Math.max(0.5, Math.min(2.0, this.scale));
         this.offZ = Math.max(-1.0, Math.min(1.0, this.offZ));
         this.offY = Math.max(-0.5, Math.min(1.5, this.offY));
         this.mount = this.mount < 0 ? 0 : Math.min(2, this.mount);
         if (this.buttons != null) {
            this.buttons.removeIf(Objects::isNull);
            if (this.buttons.isEmpty()) {
               this.buttons = null;
            } else {
               this.buttons.forEach(b -> {
                  b.floor = Math.max(0, b.floor);
                  if (b.label == null) {
                     b.label = "";
                  }

                  if (b.label.length() > 6) {
                     b.label = b.label.substring(0, 6);
                  }
               });
            }
         }
      }
   }
}
