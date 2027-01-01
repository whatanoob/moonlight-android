package com.limelight.binding.input.virtual_controller.keyboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Dims the stream below the buttons while their layout is edited, and shows the grid. */
final class LayoutGridView extends View {
    private static final int DIM_COLOR = 0x99000000;
    private static final int LINE_COLOR = 0x1AFFFFFF;
    private static final int MAJOR_LINE_COLOR = 0x33FFFFFF;
    private static final int MIDDLE_LINE_COLOR = 0x80FFFFFF;
    private static final int MAJOR_LINE_INTERVAL = 5;

    private final Paint paint = new Paint();
    private boolean gridVisible;

    LayoutGridView(Context context) {
        super(context);
    }

    void setGridVisible(boolean visible) {
        gridVisible = visible;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(DIM_COLOR);
        if (!gridVisible) {
            return;
        }

        int width = getWidth();
        int height = getHeight();
        float cellSize = new LayoutGrid(width, height).getCellSize();
        for (int i = 0; i * cellSize <= width / 2f; i++) {
            paint.setColor(getLineColor(i));
            canvas.drawLine(width / 2f - i * cellSize, 0, width / 2f - i * cellSize, height, paint);
            canvas.drawLine(width / 2f + i * cellSize, 0, width / 2f + i * cellSize, height, paint);
        }
        for (int i = 0; i * cellSize <= height / 2f; i++) {
            paint.setColor(getLineColor(i));
            canvas.drawLine(0, height / 2f - i * cellSize, width, height / 2f - i * cellSize, paint);
            canvas.drawLine(0, height / 2f + i * cellSize, width, height / 2f + i * cellSize, paint);
        }
    }

    private static int getLineColor(int index) {
        return index == 0 ? MIDDLE_LINE_COLOR : index % MAJOR_LINE_INTERVAL == 0 ? MAJOR_LINE_COLOR : LINE_COLOR;
    }
}
