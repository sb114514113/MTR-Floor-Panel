package com.pixel.mtrpanel;

/** 面板上"第几行/第几列"和"电梯第几层"之间的换算规则，服务端/客户端都能调用（纯数学）。 */
public final class PanelLayout {
    /** 一列最多画几行按钮。 */
    public static final int MAX_ROWS = 8;
    /** 盘面列数不再设上限：楼层再多也全部画出来，不滚动（宽度超出轿厢时按比例缩一缩按钮）。 */
    public static final int MAX_COLUMNS = 16;

    private PanelLayout() {
    }

    /** 单列布局最多几行（贴墙方块面板用）。 */
    public static int visibleRows(int total) {
        return Math.min(Math.max(total, 0), MAX_ROWS);
    }

    /** 楼层多于 MAX_ROWS 时，窗口跟着轿厢当前楼层滚动，永远能看到当前层附近的按钮。 */
    public static int windowStart(int total, int currentIndex) {
        final int visible = visibleRows(total);
        if (total <= MAX_ROWS) {
            return 0;
        }
        final int centred = currentIndex - visible / 2;
        return Math.max(0, Math.min(centred, total - visible));
    }

    /** 行号 0 = 面板最上面一行（对应最高/最靠后的楼层，和 MTR 选层界面的列表顺序一致）。 */
    public static int rowToFloorIndex(int total, int currentIndex, int row, int visible) {
        return windowStart(total, currentIndex) + (visible - 1 - row);
    }

    // ------------------------------------------------------------ 轿厢操作盘（多列）布局

    /** 楼层多到一列 8 个放不下时，盘面分成几列（每列最多 8 个，全画出来、不滚动）。 */
    public static int columns(int total) {
        if (total <= MAX_ROWS) {
            return 1;
        }
        final int columns = (total + MAX_ROWS - 1) / MAX_ROWS;
        return Math.min(columns, MAX_COLUMNS);
    }

    /** 每列几行：把楼层在几列之间平分，单列不超过 8 行。 */
    public static int rowsPerColumn(int total, int columns) {
        final int shown = Math.min(Math.max(total, 0), columns * MAX_ROWS);
        if (shown <= 0) {
            return 0;
        }
        return Math.min(MAX_ROWS, (shown + columns - 1) / columns);
    }

    /**
     * 楼层序号 → 在盘面上的位置。层 0 = 最靠门那一列的最下面一格，
     * 楼层从小到大往上排，排满一列再往远离门的方向开下一列。
     */
    public static int floorToColumn(int floorIndex, int rows) {
        return rows <= 0 ? 0 : floorIndex / rows;
    }

    public static int floorToRowFromBottom(int floorIndex, int rows) {
        return rows <= 0 ? 0 : floorIndex % rows;
    }
}
