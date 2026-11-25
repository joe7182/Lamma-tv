package tv.lamma;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

/**
 * Lamma's mark in Home's top right corner: an eight-pointed star in gold beside the name. A view of its
 * own, over whatever the backdrop is (the theme's pictures or the drawn skyline).
 */
final class LammaMarkView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean arabic;

    LammaMarkView(Context context, boolean arabic) {
        super(context);
        this.arabic = arabic;
        setFocusable(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    protected void onDraw(Canvas c) {
        // Drawn in a 1920 by 1080 design, scaled to the screen.
        float s = getHeight() / 1080f, w = getWidth() / s;
        c.scale(s, s);
        paint.setColor(0xFFE9B949);
        paint.setAlpha(235);
        for (int turn = 0; turn < 2; turn++) {
            c.save();
            c.rotate(turn * 45, w - 124, 98);
            c.drawRect(w - 124 - 11, 98 - 11, w - 124 + 11, 98 + 11, paint);
            c.restore();
        }
        text.setColor(Color.WHITE);
        text.setTypeface(LammaFont.bold(getContext()));
        text.setTextSize(40);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setAlpha(235);
        text.setShadowLayer(8, 0, 2, 0x80000000);
        c.drawText(arabic ? "لمّة" : "Lamma", w - 152, 112, text);
    }
}
