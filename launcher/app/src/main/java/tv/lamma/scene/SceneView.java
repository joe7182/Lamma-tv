package tv.lamma.scene;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import tv.lamma.Lamma;
import tv.lamma.LammaFont;
import tv.lamma.core.Cities;
import tv.lamma.core.PrayerTimes;

/**
 * Lamma's living backdrop: the skyline of the family's country under a sky that follows the real time of
 * day there. Dawn, day, sunset and night are blended from the city's own sunrise and sunset; stars
 * twinkle, clouds drift, a few windows flicker and the sea shimmers. Everything is drawn from shapes, so
 * there is no picture to license.
 *
 * Cost matters on a TV: the land, with all its shapes, is painted into one bitmap on a background thread
 * and repainted only when the light has changed (at most once a minute, around dawn and dusk). A frame is
 * then the sky's gradient, that bitmap, and a few hundred dots and lines. It animates only while it is on
 * screen.
 *
 * On a small TV, or when its owner asks (Lamma.liveBackdrop), the backdrop is still: the same picture for
 * the hour, redrawn once a minute and never animated, which costs next to nothing.
 */
public final class SceneView extends View {

    /** The design canvas every skyline is drawn on, and the line where land meets sky. */
    static final float W = 1920, H = 1080, B = 700;
    private static final long FRAME_MILLIS = 100;
    private static final long REFRESH_MILLIS = 20_000;
    private static final long REPAINT_MILLIS = 60_000;
    private static final long STILL_MILLIS = 60_000;

    /** One look of the sky. Scenes are blends of two of these. */
    static final class Key {
        final int top, middle, horizon, far, mid, near;
        final float stars, lights, sun, accent;

        Key(int top, int middle, int horizon, int far, int mid, int near, float stars, float lights, float sun,
            float accent) {
            this.top = top;
            this.middle = middle;
            this.horizon = horizon;
            this.far = far;
            this.mid = mid;
            this.near = near;
            this.stars = stars;
            this.lights = lights;
            this.sun = sun;
            this.accent = accent;
        }

        static Key blend(Key a, Key b, float t) {
            return new Key(mix(a.top, b.top, t), mix(a.middle, b.middle, t), mix(a.horizon, b.horizon, t),
                    mix(a.far, b.far, t), mix(a.mid, b.mid, t), mix(a.near, b.near, t),
                    a.stars + (b.stars - a.stars) * t, a.lights + (b.lights - a.lights) * t,
                    a.sun + (b.sun - a.sun) * t, a.accent + (b.accent - a.accent) * t);
        }

        /** Changes when the picture of the land would look different. */
        int signature() {
            return ((top * 31 + horizon) * 31 + mid) * 31 + near + Math.round(lights * 50) * 7919
                    + Math.round(accent * 50) * 104729;
        }
    }

    static final Key NIGHT = new Key(0xFF060A1C, 0xFF101A44, 0xFF2C3D80, 0xFF141C40, 0xFF090D22, 0xFF04060D,
            1f, 1f, 0f, 0.30f);
    static final Key DAWN = new Key(0xFF24345F, 0xFF7E6A8E, 0xFFF3A77C, 0xFF6A5578, 0xFF3A2C4C, 0xFF17111F,
            0.15f, 0.45f, 1f, 0.40f);
    static final Key DAY = new Key(0xFF1C4C8A, 0xFF4C8FCB, 0xFFA9D6EE, 0xFF6E96B8, 0xFF2F506E, 0xFF12202E,
            0f, 0f, 1f, 0.62f);
    static final Key GOLD = new Key(0xFF2A2756, 0xFF9A5A66, 0xFFF39A45, 0xFF7B4656, 0xFF3A2130, 0xFF160D14,
            0.05f, 0.55f, 1f, 0.45f);
    static final Key DUSK = new Key(0xFF10163E, 0xFF3A2C60, 0xFF8A4A72, 0xFF2C2350, 0xFF160F2C, 0xFF07060F,
            0.7f, 1f, 0f, 0.28f);

    static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        return Color.argb(
                (int) (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t),
                (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    /** The sky at {@code now} for a day whose sun rises and sets at these local minutes. */
    static Key at(float now, float rise, float set) {
        float[] times = {rise - 75, rise - 20, rise + 45, set - 80, set - 12, set + 28, set + 75};
        Key[] keys = {NIGHT, DAWN, DAY, DAY, GOLD, DUSK, NIGHT};
        if (now <= times[0] || now >= times[times.length - 1]) return NIGHT;
        for (int i = 1; i < times.length; i++) {
            if (now <= times[i]) {
                return Key.blend(keys[i - 1], keys[i], (now - times[i - 1]) / (times[i] - times[i - 1]));
            }
        }
        return NIGHT;
    }

    private static final ExecutorService PAINTER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "lamma-scene");
        t.setPriority(Thread.MIN_PRIORITY);
        t.setDaemon(true);
        return t;
    });

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF rect = new RectF();
    private final Path crescent = new Path();
    private final float[] stars = new float[4 * 130];
    private final float[] clouds = new float[5 * 4];
    private final float[] glints = new float[4 * 60];
    private final long born = SystemClock.uptimeMillis();

    private Skylines.Scene scene;
    private String sceneCountry;
    private String overrideCountry;
    private int overrideMinute = -1;
    private boolean caption = true;
    private long refreshedAt;
    private float now = 720, rise = 360, set = 1080;
    private boolean arabic;
    private boolean live = true;
    private Shader skyShader;
    private int skyHash;

    /** The painted land and what it was painted for. Swapped in on the main thread. */
    private Bitmap land;
    private Skylines.Scene landScene;
    private int landSignature;
    private long landAt;
    private boolean painting;
    /** The windows that flicker, picked out of the scene's lights once: x, y, w, h, phase. */
    private float[] flicker = new float[0];

    /**
     * Puts the drawn skyline behind Home. False, with nothing changed, if it cannot be made: the caller
     * then keeps the launcher's own backdrop.
     */
    public static boolean attach(Context context, android.view.ViewGroup root) {
        try {
            root.addView(new SceneView(context), 0, new android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT));
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public SceneView(Context context) {
        super(context);
        Random r = new Random(11);
        for (int i = 0; i < stars.length; i += 4) {
            stars[i] = r.nextFloat() * W;
            // More stars high up, fewer near the horizon's haze.
            stars[i + 1] = (float) Math.pow(r.nextFloat(), 1.5) * (B - 60);
            stars[i + 2] = 0.8f + r.nextFloat() * 1.9f;
            stars[i + 3] = r.nextFloat() * 6.28f;
        }
        for (int i = 0; i < clouds.length; i += 4) {
            clouds[i] = r.nextFloat() * (W + 600);
            clouds[i + 1] = 150 + r.nextFloat() * 330;
            clouds[i + 2] = 0.6f + r.nextFloat() * 0.9f;
            clouds[i + 3] = 3.5f + r.nextFloat() * 5f;
        }
        for (int i = 0; i < glints.length; i += 4) {
            glints[i] = r.nextFloat() * W;
            glints[i + 1] = B + 10 + (float) Math.pow(r.nextFloat(), 1.4) * (H - B - 20);
            glints[i + 2] = 14 + r.nextFloat() * 46;
            glints[i + 3] = r.nextFloat() * 6.28f;
        }
        Path bite = new Path();
        crescent.addCircle(0, 0, 44, Path.Direction.CW);
        bite.addCircle(44 * 0.42f, -44 * 0.14f, 44 * 0.88f, Path.Direction.CW);
        crescent.op(bite, Path.Op.DIFFERENCE);
    }

    /** Preview: show this country at this minute of the day whatever the settings and the clock say. */
    public void preview(String country, int minute) {
        overrideCountry = country;
        overrideMinute = minute;
        refreshedAt = 0;
        landAt = 0;
        invalidate();
    }

    public void setCaption(boolean on) {
        caption = on;
    }

    /** Reads the country, its city's sunrise and sunset, and the local time. Cheap; done every 20 seconds. */
    private void refresh() {
        refreshedAt = SystemClock.uptimeMillis();
        arabic = Lamma.arabic(getContext());
        // A preview always moves; Home follows the owner's choice and the TV's size.
        live = overrideCountry != null || Lamma.liveBackdrop(getContext());
        String country = overrideCountry != null ? overrideCountry : Lamma.country(getContext());
        if (scene == null || !country.equals(sceneCountry)) {
            scene = Skylines.of(country);
            sceneCountry = country;
            int count = 0;
            float[] l = scene.lights;
            for (int i = 0; i + 4 < l.length; i += 5) if (l[i + 4] > 5.4f) count++;
            flicker = new float[count * 5];
            for (int i = 0, o = 0; i + 4 < l.length; i += 5) {
                if (l[i + 4] > 5.4f) {
                    System.arraycopy(l, i, flicker, o, 5);
                    o += 5;
                }
            }
        }
        Cities.City city = overrideCountry != null ? Cities.find(country, "") : Lamma.city(getContext());
        ZoneId zone = city == null ? ZoneId.systemDefault() : Lamma.zone(city.country);
        if (city != null) {
            int[] times = PrayerTimes.minutes(LocalDate.now(zone), city.latitude, city.longitude, zone,
                    PrayerTimes.Method.MWL);
            if (times != null) {
                rise = times[PrayerTimes.SUNRISE];
                set = times[PrayerTimes.MAGHRIB];
            }
        }
        now = overrideMinute >= 0 ? overrideMinute : LocalTime.now(zone).toSecondOfDay() / 60f;
        // Debug builds only: a saved minute of the day stands in for the clock, to check Home at any hour.
        boolean debuggable = (getContext().getApplicationInfo().flags
                & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        int testMinute = debuggable ? Lamma.prefs(getContext()).getInt("lamma_test_minute", -1) : -1;
        if (overrideMinute < 0 && testMinute >= 0) now = testMinute;
    }

    /** Full resolution, or 720 lines on a TV that is short of memory. */
    private float landScale(float viewScale) {
        ActivityManager am = (ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE);
        boolean small = am != null && (am.isLowRamDevice() || am.getMemoryClass() < 128);
        return small ? Math.min(viewScale, 720f / H) : Math.min(viewScale, 1f);
    }

    /** Starts painting the land for this light, off the main thread, unless it is already current or under way. */
    private void paintLandIfStale(Key k, float viewScale) {
        long time = SystemClock.uptimeMillis();
        boolean current = land != null && landScene == scene && landSignature == k.signature();
        if (painting || current || (land != null && landScene == scene && time - landAt < REPAINT_MILLIS)) return;
        painting = true;
        final Skylines.Scene target = scene;
        final float s = landScale(viewScale);
        final boolean ar = arabic, withCaption = caption;
        final Context context = getContext();
        PAINTER.execute(() -> {
            Bitmap fresh = null;
            try {
                fresh = Bitmap.createBitmap(Math.round(W * s), Math.round(H * s), Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(fresh);
                c.scale(s, s);
                new LandPainter(context).paint(c, target, k, ar, withCaption);
            } catch (OutOfMemoryError | RuntimeException e) {
                fresh = null;
            }
            final Bitmap done = fresh;
            post(() -> {
                painting = false;
                landAt = SystemClock.uptimeMillis();
                if (done == null) return;
                Bitmap old = land;
                land = done;
                landScene = target;
                landSignature = k.signature();
                if (old != null) old.recycle();
                invalidate();
            });
        });
    }

    @Override
    protected void onDraw(Canvas c) {
        if (SystemClock.uptimeMillis() - refreshedAt > REFRESH_MILLIS) refresh();
        // Still: time stands at one moment, so stars, clouds and water keep one pleasant arrangement.
        float t = live ? (SystemClock.uptimeMillis() - born) / 1000f : 40f;
        Key k = at(now, rise, set);
        // Fill the screen, keeping the design's proportions (a 16:9 TV shows all of it).
        float scale = Math.max(getWidth() / W, getHeight() / H);
        paintLandIfStale(k, scale);
        c.save();
        c.translate((getWidth() - W * scale) / 2, (getHeight() - H * scale) / 2);
        c.scale(scale, scale);

        drawSky(c, k, t);
        if (land != null && landScene == scene) {
            rect.set(0, 0, W, H);
            c.drawBitmap(land, null, rect, bitmapPaint);
            drawLive(c, k, t);
        } else {
            // The very first frames, before the land is painted: night ground rather than a flash of sky.
            paint.setColor(k.near);
            c.drawRect(0, B, W, H, paint);
        }
        c.restore();
        if (getWindowVisibility() == VISIBLE && isShown()) postInvalidateDelayed(live ? FRAME_MILLIS : STILL_MILLIS);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (land != null) {
            land.recycle();
            land = null;
        }
    }

    private void drawSky(Canvas c, Key k, float t) {
        int hash = k.top * 31 + k.middle * 17 + k.horizon;
        if (skyShader == null || hash != skyHash) {
            skyHash = hash;
            skyShader = new LinearGradient(0, 0, 0, B, new int[]{k.top, k.middle, k.horizon},
                    new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP);
        }
        paint.setShader(skyShader);
        c.drawRect(0, 0, W, B + 2, paint);
        paint.setShader(null);

        if (k.stars > 0.02f) {
            paint.setColor(Color.WHITE);
            for (int i = 0; i < stars.length; i += 4) {
                float twinkle = 0.62f + 0.38f * (float) Math.sin(t * (0.6f + stars[i + 2] * 0.5f) + stars[i + 3]);
                paint.setAlpha((int) (255 * k.stars * twinkle * Math.min(1f, stars[i + 2] / 2.2f + 0.25f)));
                c.drawCircle(stars[i], stars[i + 1], stars[i + 2], paint);
            }
            paint.setAlpha(255);
        }

        // The sun crosses the clear middle of the sky, away from the clock and the landmarks.
        float day = Math.max(0, Math.min(1, (now - rise) / Math.max(1, set - rise)));
        if (k.sun > 0.02f) {
            float height = (float) Math.sin(Math.PI * day);
            float sx = 1180 - 420 * day, sy = B + 40 - height * 520;
            int core = mix(0xFFFFF6D8, 0xFFFFA24A, 1 - height), glow = mix(0xFFFFF0C0, 0xFFFF8A3A, 1 - height);
            // Two soft discs stand in for a glow; a gradient here would be rebuilt every frame.
            paint.setColor(glow);
            paint.setAlpha((int) (26 * k.sun));
            c.drawCircle(sx, sy, 210, paint);
            paint.setAlpha((int) (46 * k.sun));
            c.drawCircle(sx, sy, 110, paint);
            paint.setColor(core);
            paint.setAlpha((int) (255 * k.sun));
            c.drawCircle(sx, sy, 46, paint);
            paint.setAlpha(255);
        }
        if (k.stars > 0.25f) {
            // A crescent that drifts a little through the night.
            float night = now < rise ? (now + 1440 - set) : (now - set);
            float f = Math.max(0, Math.min(1, night / Math.max(1, 1440 - (set - rise))));
            c.save();
            c.translate(1240 - 380 * f, 250 - (float) Math.sin(Math.PI * f) * 110);
            paint.setColor(0xFFFFF4D6);
            paint.setAlpha((int) (255 * Math.min(1f, (k.stars - 0.25f) * 1.6f)));
            c.drawPath(crescent, paint);
            paint.setAlpha(255);
            c.restore();
        }

        // A few long, thin clouds, lit from the horizon.
        paint.setColor(mix(k.horizon, 0xFFFFFFFF, 0.35f));
        paint.setAlpha((int) (255 * (0.10f + 0.16f * k.sun)));
        for (int i = 0; i < clouds.length; i += 4) {
            float x = (clouds[i] + t * clouds[i + 3]) % (W + 600) - 300;
            float y = clouds[i + 1], size = clouds[i + 2];
            rect.set(x - 190 * size, y - 16 * size, x + 190 * size, y + 16 * size);
            c.drawOval(rect, paint);
            rect.set(x - 110 * size, y - 30 * size, x + 60 * size, y + 6 * size);
            c.drawOval(rect, paint);
            rect.set(x - 20 * size, y - 22 * size, x + 150 * size, y + 12 * size);
            c.drawOval(rect, paint);
        }
        paint.setAlpha(255);
    }

    /** What moves in front of the painted land: light on the water, and the windows that flicker. */
    private void drawLive(Canvas c, Key k, float t) {
        if (scene.water) {
            paint.setColor(mix(k.horizon, 0xFFFFFFFF, 0.5f));
            paint.setStrokeWidth(2);
            float strength = 0.5f + 0.5f * Math.max(k.sun, k.lights * 0.6f);
            for (int i = 0; i < glints.length; i += 4) {
                float a = (float) Math.sin(t * 0.9f + glints[i + 3]);
                if (a <= 0) continue;
                paint.setAlpha((int) (64 * a * strength));
                float shift = (float) Math.sin(t * 0.25f + glints[i + 3]) * 8;
                c.drawLine(glints[i] + shift, glints[i + 1], glints[i] + shift + glints[i + 2], glints[i + 1], paint);
            }
            paint.setAlpha(255);
        }
        if (k.lights > 0.03f) {
            paint.setColor(0xFFFFD98A);
            for (int i = 0; i + 4 < flicker.length; i += 5) {
                float on = 0.5f + 0.5f * (float) Math.sin(t * 0.35f + flicker[i + 4] * 9);
                paint.setAlpha((int) (235 * k.lights * on));
                c.drawRect(flicker[i], flicker[i + 1], flicker[i] + flicker[i + 2], flicker[i + 1] + flicker[i + 3],
                        paint);
            }
            paint.setAlpha(255);
        }
    }

    /** Paints everything that stands still into the land bitmap. Used on the painter thread, one at a time. */
    private static final class LandPainter {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Context context;

        LandPainter(Context context) {
            this.context = context;
        }

        void paint(Canvas c, Skylines.Scene scene, Key k, boolean arabic, boolean caption) {
            int far = tint(scene, k.far, k), mid = tint(scene, k.mid, k);
            paint.setColor(far);
            c.drawPath(scene.far, paint);
            for (Skylines.Tinted a : scene.farAccents) {
                paint.setColor(mix(far, a.color, k.accent * a.strength));
                c.drawPath(a.path, paint);
            }
            // Haze where the far land meets the sky, so the near shapes stand in front of it.
            paint.setShader(new LinearGradient(0, B - 150, 0, B, k.horizon & 0x00FFFFFF,
                    (k.horizon & 0x00FFFFFF) | 0x66000000, Shader.TileMode.CLAMP));
            c.drawRect(0, B - 150, W, B, paint);
            paint.setShader(null);

            if (scene.water) {
                paint.setShader(new LinearGradient(0, B, 0, H, mix(k.horizon, k.mid, 0.50f),
                        mix(k.mid, k.near, 0.8f), Shader.TileMode.CLAMP));
                c.drawRect(0, B - 1, W, H, paint);
                paint.setShader(null);
                // The skyline, upside down and squashed, as its reflection.
                c.save();
                c.translate(0, B);
                c.scale(1, -0.42f);
                c.translate(0, -B);
                paint.setColor(mid);
                paint.setAlpha(120);
                c.drawPath(scene.mid, paint);
                paint.setAlpha(255);
                c.restore();
            } else {
                paint.setColor(mix(k.mid, k.near, 0.55f));
                c.drawRect(0, B - 1, W, H, paint);
            }

            paint.setColor(mid);
            c.drawPath(scene.mid, paint);
            for (Skylines.Tinted a : scene.accents) {
                paint.setColor(mix(mid, a.color, k.accent * a.strength));
                c.drawPath(a.path, paint);
            }
            if (k.lights >= 0.03f) {
                float[] l = scene.lights;
                for (int i = 0; i + 4 < l.length; i += 5) {
                    if (l[i + 4] > 5.4f) continue;   // the flickering ones are drawn live
                    paint.setColor(l[i + 4] < 1.1f ? 0xFFBFE4FF : 0xFFFFD98A);
                    paint.setAlpha((int) (235 * k.lights));
                    c.drawRect(l[i], l[i + 1], l[i] + l[i + 2], l[i + 1] + l[i + 3], paint);
                }
                for (Skylines.Tinted glow : scene.glows) {
                    paint.setColor(glow.color);
                    paint.setAlpha((int) (255 * k.lights * glow.strength));
                    c.drawPath(glow.path, paint);
                }
                paint.setAlpha(255);
            }
            paint.setColor(k.near);
            c.drawPath(scene.near, paint);

            // A soft shade under the clock and over the dock, so words stay readable on any sky.
            paint.setShader(new LinearGradient(0, 560, 0, H, 0x00000000, 0x70000000, Shader.TileMode.CLAMP));
            c.drawRect(0, 560, W, H, paint);
            paint.setShader(new RadialGradient(260, 170, 720, 0x59000000, 0x00000000, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, 1000, 800, paint);
            paint.setShader(null);

            if (!caption) return;
            text.setColor(Color.WHITE);
            if (!scene.caption(arabic).isEmpty()) {
                text.setTypeface(LammaFont.regular(context));
                text.setTextSize(22);
                text.setTextAlign(Paint.Align.RIGHT);
                text.setAlpha(150);
                c.drawText(scene.caption(arabic), W - 64, H - 34, text);
            }
            // Lamma's mark is a view of its own now (LammaMarkView), so it shows over pictures too.
        }

        /** A scene may lean its land towards its own colour by day (Petra's rose rock, the Hajar's ochre). */
        private static int tint(Skylines.Scene scene, int colour, Key k) {
            return scene.tint == 0 ? colour : mix(colour, scene.tint, k.accent * scene.tintStrength);
        }
    }
}
