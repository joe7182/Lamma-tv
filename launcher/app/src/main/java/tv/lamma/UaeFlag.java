package tv.lamma;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * The UAE flag, drawn rather than shown as an emoji: many TVs have no colour emoji font, and a drawn flag
 * is sharp at any size. Proportions 1:2; a red band at the hoist, a quarter of the width, then green, white
 * and black stripes. A thin light edge keeps the black stripe visible on a night backdrop.
 */
public final class UaeFlag extends Drawable {

    public static final int RED = 0xFFEF3340, GREEN = 0xFF009739, WHITE = 0xFFFFFFFF, BLACK = 0xFF000000;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int width, height;

    /** @param heightPx the flag's height in pixels; the width is twice that. */
    public UaeFlag(int heightPx) {
        this.height = heightPx;
        this.width = heightPx * 2;
    }

    @Override
    public int getIntrinsicWidth() {
        return width;
    }

    @Override
    public int getIntrinsicHeight() {
        return height;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        paint(canvas, paint, b.left, b.top, b.width(), b.height());
    }

    /** Draws the flag into the given box; also used by screens that paint by hand. */
    public static void paint(Canvas c, Paint p, float left, float top, float w, float h) {
        float r = h * 0.08f;
        int save = c.save();
        android.graphics.Path clip = new android.graphics.Path();
        clip.addRoundRect(new RectF(left, top, left + w, top + h), r, r, android.graphics.Path.Direction.CW);
        c.clipPath(clip);
        float band = w / 4f, stripe = h / 3f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(GREEN);
        c.drawRect(left + band, top, left + w, top + stripe, p);
        p.setColor(WHITE);
        c.drawRect(left + band, top + stripe, left + w, top + 2 * stripe, p);
        p.setColor(BLACK);
        c.drawRect(left + band, top + 2 * stripe, left + w, top + h, p);
        p.setColor(RED);
        c.drawRect(left, top, left + band, top + h, p);
        c.restoreToCount(save);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, h * 0.04f));
        p.setColor(0x80FFFFFF);
        c.drawRoundRect(new RectF(left, top, left + w, top + h), r, r, p);
        p.setStyle(Paint.Style.FILL);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
