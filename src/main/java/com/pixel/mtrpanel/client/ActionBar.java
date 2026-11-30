package com.pixel.mtrpanel.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.util.Locale;

/**
 * 轿厢里那行"按…选择楼层"是 MTR 的 MainRenderer 每帧往动作栏（actionbar）发的一条消息：
 *     clientPlayerEntity.sendMessage(TranslationProvider.GUI_MTR_PRESS_TO_SELECT_FLOOR, true)
 * 它不走资源包的语言文件（改 lang 覆盖不到），是实打实的一条动作栏文本，所以只能在这里清掉。
 *
 * 做法：我们的渲染阶段（AFTER_TRANSLUCENT_BLOCKS）晚于 MTR 发这条消息（实体渲染阶段），
 * 看到动作栏里正是这句时把显示计时归零，这一帧就不会把它画出来；下一帧 MTR 再发，我们再清。
 * 玩家自己的动作栏提示（按下某层、开门/关门）内容不同，不会误清。
 */
public final class ActionBar {

    private static Field timeField;
    private static Field messageField;
    private static boolean resolved;
    private static boolean logged;

    private ActionBar() {
    }

    public static void hideLiftHint() {
        final Minecraft minecraft = Minecraft.getInstance();
        final Object gui = minecraft.gui;
        if (gui == null) {
            return;
        }
        try {
            if (!resolved) {
                final Class<?> guiClass = gui.getClass();
                timeField = find(guiClass, "overlayMessageTime", "field_7371_");
                messageField = find(guiClass, "overlayMessageString", "overlayMessage", "field_7372_");
                resolved = true;
                if (timeField == null || messageField == null) {
                    log("动作栏字段没找到，改用直接覆盖方式");
                }
            }
            if (timeField == null || messageField == null) {
                // 兜底：拿不到内部字段就直接用公有接口把动作栏内容盖成空白
                minecraft.gui.setOverlayMessage(Component.empty(), false);
                return;
            }
            if (timeField.getInt(gui) <= 0) {
                return;
            }
            final Object raw = messageField.get(gui);
            if (!(raw instanceof Component component)) {
                return;
            }
            // 注意：Component#toString 只给 JSON（{"translate":"gui.mtr.press_to_select_floor"...}），
            // 拿不到已翻译的文本，必须用 getString()
            final String text = component.getString().toLowerCase(Locale.ROOT);
            final String key = component.toString().toLowerCase(Locale.ROOT);
            if (text.contains("选择楼层") || text.contains("select floor")
                    || key.contains("press_to_select_floor")) {
                timeField.setInt(gui, 0);
            }
        } catch (Throwable throwable) {
            if (!logged) {
                logged = true;
                log("清理动作栏提示失败: " + throwable);
            }
        }
    }

    private static Field find(Class<?> start, String... names) {
        Class<?> current = start;
        while (current != null) {
            for (String name : names) {
                try {
                    final Field field = current.getDeclaredField(name);
                    field.setAccessible(true);
                    return field;
                } catch (NoSuchFieldException ignored) {
                }
            }
            current = current.getSuperclass();
        }
        return null;
    }

    private static void log(String message) {
        com.pixel.mtrpanel.MtrPanelMod.LOGGER.info("[mtr_floor_panel] actionbar: " + message);
    }
}
