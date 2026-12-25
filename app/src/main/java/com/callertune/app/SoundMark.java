package com.callertune.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** A small bar pattern made from the ringtone's name, so each tone has its own mark. */
public class SoundMark extends View {
    private static final int BARS = 9;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int seed;

    public SoundMark(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setColor(Design.of(context).accent);
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setSeed(String text) {
        seed = text.hashCode();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        java.util.Random random = new java.util.Random(seed);
        float step = getWidth() / (float) BARS;
        float width = step * 0.45f;
        paint.setStrokeWidth(width);
        for (int i = 0; i < BARS; i++) {
            float half = (0.15f + 0.85f * random.nextFloat()) * (getHeight() - width) / 2f;
            float x = step * i + step / 2f;
            canvas.drawLine(x, getHeight() / 2f - half, x, getHeight() / 2f + half, paint);
        }
    }
}