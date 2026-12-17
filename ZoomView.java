package com.sc8.app.ui;

import android.content.Context;
import android.graphics.*;
import android.view.*;

/** Image zoomable. À l'échelle 1 : balayage ou toucher sur les bords pour changer de page. */
class ZoomView extends View {
    interface Turn { void turn(int delta); }

    boolean rtl;
    private Bitmap bitmap;
    private float zoom = 1, x, y;
    private final Turn turn;
    private final ScaleGestureDetector pinch;
    private final GestureDetector gestures;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);

    ZoomView(Context c, Turn t) {
        super(c);
        turn = t;
        pinch = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                zoom = Math.max(1, Math.min(5, zoom * d.getScaleFactor()));
                invalidate();
                return true;
            }
        });
        gestures = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onDoubleTap(MotionEvent e) { zoom = zoom > 1 ? 1 : 2.5f; x = y = 0; invalidate(); return true; }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                if (zoom > 1) return true;
                float third = getWidth() / 3f;
                int dir = e.getX() < third ? -1 : e.getX() > 2 * third ? 1 : 0;
                if (dir != 0) turn.turn(rtl ? -dir : dir);
                return true;
            }
            @Override public boolean onScroll(MotionEvent a, MotionEvent b, float dx, float dy) {
                if (zoom > 1) { x -= dx; y -= dy; invalidate(); }
                return true;
            }
            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (zoom == 1 && a != null && Math.abs(vx) > Math.abs(vy)) {
                    int dir = vx < 0 ? 1 : -1;
                    turn.turn(rtl ? -dir : dir);
                }
                return true;
            }
        });
    }

    void show(Bitmap b) {
        Bitmap old = bitmap;
        bitmap = b;
        zoom = 1; x = y = 0;
        invalidate();
        if (old != null && old != b) old.recycle();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        pinch.onTouchEvent(e);
        if (!pinch.isInProgress()) gestures.onTouchEvent(e);
        return true;
    }

    @Override protected void onDraw(Canvas c) {
        if (bitmap == null) return;
        float s = Math.min(getWidth() / (float) bitmap.getWidth(), getHeight() / (float) bitmap.getHeight()) * zoom;
        float w = bitmap.getWidth() * s, h = bitmap.getHeight() * s;
        float mx = Math.max(0, (w - getWidth()) / 2), my = Math.max(0, (h - getHeight()) / 2);
        x = Math.max(-mx, Math.min(mx, x));
        y = Math.max(-my, Math.min(my, y));
        float left = (getWidth() - w) / 2 + x, top = (getHeight() - h) / 2 + y;
        c.drawBitmap(bitmap, null, new RectF(left, top, left + w, top + h), paint);
    }
}
