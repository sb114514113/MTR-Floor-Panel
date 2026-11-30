package com.pixel.mtrpanel.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.pixel.mtrpanel.MtrPanelMod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 每台电梯一份"操作盘清单"：可以挂多块盘（右墙 / 左墙 / 正面），每块盘各有自己的
 * 大小、上下位置、前后位置、离墙距离（厘米）。
 * 纯客户端设置，存在 config/mtr_floor_panel-panelprefs.json，按电梯 id 区分。
 */
public final class PanelPrefs {

    /** 一台电梯最多挂几块盘。 */
    public static final int MAX_PANELS = 4;

    /** 这块盘上的一个楼层按钮：实际去第几层（floor）＋ 显示成什么（label）。 */
    public static final class BtnDef {
        public int floor;
        public String label = "1";

        public BtnDef() {
        }

        public BtnDef(int floor, String label) {
            this.floor = floor;
            this.label = label;
        }

        public BtnDef copy() {
            return new BtnDef(floor, label);
        }
    }

    /** 一块操作盘的外观参数；默认值就是 1.10.x 一直用的那套（右墙、20 cm、100%）。 */
    public static final class Panel {
        public double gapCm = 20.0;
        public double scale = 1.0;
        public double offZ = 0.0;
        public double offY = 0.0;
        /** 贴哪面墙：0 右墙 / 1 左墙 / 2 正面（对着门的墙）。 */
        public int mount = 0;
        /** 自定义楼层按钮列表（从下往上）；null = 直接用 MTR 电梯的楼层。 */
        public java.util.List<BtnDef> buttons;

        public Panel copy() {
            final Panel p = new Panel();
            p.gapCm = gapCm;
            p.scale = scale;
            p.offZ = offZ;
            p.offY = offY;
            p.mount = mount;
            if (buttons != null) {
                p.buttons = new java.util.ArrayList<>();
                buttons.forEach(b -> p.buttons.add(b.copy()));
            }
            return p;
        }

        /** 这一块盘恢复默认（不影响同电梯的其它盘）。 */
        public void reset() {
            gapCm = 20.0;
            scale = 1.0;
            offZ = 0.0;
            offY = 0.0;
            mount = 0;
            buttons = null;
        }

        public void clamp() {
            gapCm = Math.max(0.0, Math.min(60.0, gapCm));
            scale = Math.max(0.5, Math.min(2.0, scale));
            offZ = Math.max(-1.0, Math.min(1.0, offZ));
            offY = Math.max(-0.5, Math.min(1.5, offY));
            mount = mount < 0 ? 0 : Math.min(2, mount);
            if (buttons != null) {
                buttons.removeIf(java.util.Objects::isNull);
                if (buttons.isEmpty()) {
                    buttons = null;
                } else {
                    buttons.forEach(b -> {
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

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Map<String, List<Panel>> map;
    private static boolean dirty;

    private PanelPrefs() {
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("mtr_floor_panel-panelprefs.json");
    }

    private static void load() {
        if (map != null) {
            return;
        }
        map = new LinkedHashMap<>();
        try {
            final Path path = file();
            if (Files.exists(path)) {
                try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                    final JsonObject root = GSON.fromJson(reader, JsonObject.class);
                    if (root != null) {
                        root.entrySet().forEach(entry -> map.put(entry.getKey(), parse(entry.getValue())));
                    }
                }
            }
        } catch (Throwable throwable) {
            MtrPanelMod.LOGGER.warn("[mtr_floor_panel] 读取面板设置失败", throwable);
        }
    }

    /** 兼容老格式（一台电梯一个对象）和新格式（一台电梯一个数组）。 */
    private static List<Panel> parse(JsonElement element) {
        final List<Panel> panels = new ArrayList<>();
        try {
            if (element != null && element.isJsonArray()) {
                for (JsonElement item : element.getAsJsonArray()) {
                    panels.add(GSON.fromJson(item, Panel.class));
                }
            } else if (element != null && element.isJsonObject()) {
                panels.add(GSON.fromJson(element, Panel.class));
            }
        } catch (Throwable ignored) {
        }
        panels.removeIf(java.util.Objects::isNull);
        if (panels.isEmpty()) {
            panels.add(new Panel());
        }
        while (panels.size() > MAX_PANELS) {
            panels.remove(panels.size() - 1);
        }
        panels.forEach(Panel::clamp);
        return panels;
    }

    /** 这台电梯的盘清单（至少一块，最多 {@link #MAX_PANELS} 块）。 */
    public static List<Panel> get(String key) {
        load();
        List<Panel> panels = map.get(key);
        if (panels == null || panels.isEmpty()) {
            panels = new ArrayList<>();
            panels.add(new Panel());
            map.put(key, panels);
        }
        while (panels.size() > MAX_PANELS) {
            panels.remove(panels.size() - 1);
        }
        return panels;
    }

    /** 加一块盘（默认贴正面，省得跟现有那块叠在一起）。 */
    public static boolean add(String key) {
        final List<Panel> panels = get(key);
        if (panels.size() >= MAX_PANELS) {
            return false;
        }
        final Panel panel = new Panel();
        final boolean[] used = new boolean[3];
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

    public static boolean remove(String key, int index) {
        final List<Panel> panels = get(key);
        if (panels.size() <= 1 || index < 0 || index >= panels.size()) {
            return false;
        }
        panels.remove(index);
        dirty = true;
        return true;
    }

    public static void reset(String key) {
        load();
        final List<Panel> panels = new ArrayList<>();
        panels.add(new Panel());
        map.put(key, panels);
        dirty = true;
    }

    public static void markDirty() {
        dirty = true;
    }

    public static void save() {
        load();
        if (!dirty) {
            return;
        }
        try {
            final Path path = file();
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(map, writer);
            }
            dirty = false;
        } catch (Throwable throwable) {
            MtrPanelMod.LOGGER.warn("[mtr_floor_panel] 保存面板设置失败", throwable);
        }
    }
}
