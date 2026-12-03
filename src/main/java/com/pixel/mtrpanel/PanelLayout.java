package com.pixel.mtrpanel;

public final class PanelLayout {
   public static final int MAX_ROWS = 8;
   public static final int MAX_COLUMNS = 16;

   private PanelLayout() {
   }

   public static int visibleRows(int total) {
      return Math.min(Math.max(total, 0), 8);
   }

   public static int windowStart(int total, int currentIndex) {
      int visible = visibleRows(total);
      if (total <= 8) {
         return 0;
      } else {
         int centred = currentIndex - visible / 2;
         return Math.max(0, Math.min(centred, total - visible));
      }
   }

   public static int rowToFloorIndex(int total, int currentIndex, int row, int visible) {
      return windowStart(total, currentIndex) + (visible - 1 - row);
   }

   public static int columns(int total) {
      if (total <= 8) {
         return 1;
      } else {
         int columns = (total + 8 - 1) / 8;
         return Math.min(columns, 16);
      }
   }

   public static int rowsPerColumn(int total, int columns) {
      int shown = Math.min(Math.max(total, 0), columns * 8);
      return shown <= 0 ? 0 : Math.min(8, (shown + columns - 1) / columns);
   }

   public static int floorToColumn(int floorIndex, int rows) {
      return rows <= 0 ? 0 : floorIndex / rows;
   }

   public static int floorToRowFromBottom(int floorIndex, int rows) {
      return rows <= 0 ? 0 : floorIndex % rows;
   }
}
