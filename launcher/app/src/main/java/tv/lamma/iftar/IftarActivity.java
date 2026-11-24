package tv.lamma.iftar;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Random;

import tv.lamma.Lamma;
import tv.lamma.core.Cities;
import tv.lamma.core.PrayerTimes;

/**
 * Iftar mode: the whole screen counts down to Maghrib while the sun sinks to the horizon, then turns to
 * night with the crescent and the words for breaking the fast. The same screen counts down to Fajr for
 * suhoor. Home opens it in Ramadan (Lamma.onHomeTick); launcher settings can preview it any day.
 * Any remote button closes it.
 */
public final class IftarActivity extends Activity {

    /** PrayerTimes.MAGHRIB (iftar, the default) or PrayerTimes.FAJR (suhoor). */
    public static final String EXTRA_KIND = "kind";
    /** Preview: pretend the moment is this many seconds away, whatever the real time is. */
    public static final String EXTRA_PREVIEW_SECONDS = "preview_seconds";

    private static final long STAY_AFTER_MILLIS = 5 * 60_000L;
    private static final long STAY_AFTER_PREVIEW_MILLIS = 25_000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private IftarView view;
    private long target;
    private long leadMillis;
    private long stayAfter;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            long left = target - System.currentTimeMillis();
            if (left < -stayAfter) {
                finish();
                return;
            }
            view.set(left, leadMillis);
            handler.postDelayed(this, 250);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        int kind = getIntent().getIntExtra(EXTRA_KIND, PrayerTimes.MAGHRIB);
        boolean suhoor = kind == PrayerTimes.FAJR;
        int preview = getIntent().getIntExtra(EXTRA_PREVIEW_SECONDS, 0);
        Cities.City city = Lamma.city(this);
        int[] times = Lamma.todayTimes(this);
        String timeLine = "";
        if (preview > 0) {
            target = System.currentTimeMillis() + preview * 1000L;
            leadMillis = preview * 1000L;
            stayAfter = STAY_AFTER_PREVIEW_MILLIS;
        } else if (city != null && times != null) {
            ZoneId zone = Lamma.zone(city.country);
            target = LocalDate.now(zone).atStartOfDay(zone).plusMinutes(times[kind]).toInstant().toEpochMilli();
            leadMillis = (suhoor ? Lamma.SUHOOR_LEAD_MINUTES : Lamma.IFTAR_LEAD_MINUTES) * 60_000L;
            stayAfter = STAY_AFTER_MILLIS;
        } else {
            finish();
            return;
        }
        boolean ar = Lamma.arabic(this);
        if (city != null && times != null) {
            timeLine = Lamma.prayerName(this, kind) + " " + PrayerTimes.clock(times[kind]) + " · " + city.name(ar)
                    + " · " + (ar ? "موعد تقديري" : "estimated");
        }
        view = new IftarView(this, suhoor, ar, timeLine);
        setContentView(view);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (view != null) handler.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        finish();
        return true;
    }

    /** Sky, sun, crescent and the words; drawn by hand so it needs no pictures and scales to any TV. */
    private static final class IftarView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean suhoor, ar;
        private final String timeLine;
        private final float[] stars = new float[240];
        private long left = Long.MAX_VALUE;
        private long lead = 1;

        IftarView(Context context, boolean suhoor, boolean ar, String timeLine) {
            super(context);
            this.suhoor = suhoor;
            this.ar = ar;
            this.timeLine = timeLine;
            Random r = new Random(7);
            for (int i = 0; i < stars.length; i++) stars[i] = r.nextFloat();
            text.setTextAlign(Paint.Align.CENTER);
            text.setColor(Color.WHITE);
        }

        void set(long left, long lead) {
            this.left = left;
            this.lead = Math.max(1, lead);
            invalidate();
        }

        private static int mix(int from, int to, float t) {
            t = Math.max(0, Math.min(1, t));
            return Color.rgb(
                    (int) (Color.red(from) + (Color.red(to) - Color.red(from)) * t),
                    (int) (Color.green(from) + (Color.green(to) - Color.green(from)) * t),
                    (int) (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t));
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            boolean arrived = left <= 0;
            // 0 when the countdown starts, 1 at the moment itself.
            float progress = arrived ? 1 : 1 - Math.min(1f, left / (float) lead);
            // After the moment the sky finishes turning over about eight seconds.
            float after = arrived ? Math.min(1f, -left / 8000f) : 0;
            float horizon = h * 0.80f;

            int top, low;
            if (suhoor) {
                // Night giving way to the first light of dawn.
                top = mix(0xFF070B1E, 0xFF14254A, progress);
                low = mix(mix(0xFF101A3A, 0xFF4A4F7A, progress), 0xFFE0A070, after);
            } else {
                // Late afternoon to sunset, then night.
                top = mix(mix(0xFF2A4A7C, 0xFF2B2550, progress), 0xFF080B1F, after);
                low = mix(mix(0xFFF0B25A, 0xFFE2622E, progress), 0xFF1B1E46, after);
            }
            paint.setShader(new LinearGradient(0, 0, 0, horizon, top, low, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, horizon, paint);
            paint.setShader(null);

            float starAlpha = suhoor ? 1 - after * 0.7f : after;
            if (starAlpha > 0.02f) {
                paint.setColor(Color.WHITE);
                for (int i = 0; i + 2 < stars.length; i += 3) {
                    paint.setAlpha((int) (starAlpha * (90 + 165 * stars[i + 2])));
                    c.drawCircle(stars[i] * w, stars[i + 1] * horizon * 0.85f, 1.5f + 2f * stars[i + 2], paint);
                }
                paint.setAlpha(255);
            }

            if (!suhoor && after < 1) {
                // The sun: from a third of the way up, down behind the horizon.
                float sunY = h * 0.36f + (horizon - h * 0.36f + h * 0.02f) * progress + h * 0.10f * after;
                float sunX = ar ? w * 0.22f : w * 0.78f;
                float radius = h * 0.075f;
                paint.setShader(new RadialGradient(sunX, sunY, radius * 4.2f,
                        new int[]{0x66FFE2A0, 0x22FFB45A, 0x00FF8C3A}, null, Shader.TileMode.CLAMP));
                c.drawCircle(sunX, sunY, radius * 4.2f, paint);
                paint.setShader(null);
                paint.setColor(mix(0xFFFFF0C0, 0xFFFFA54A, progress));
                c.drawCircle(sunX, sunY, radius, paint);
            }

            float moonAlpha = suhoor ? 1 - after * 0.5f : after;
            if (moonAlpha > 0.02f) {
                float mx = ar ? w * 0.20f : w * 0.80f, my = h * 0.24f, mr = h * 0.085f;
                int layer = c.saveLayerAlpha(mx - mr * 2, my - mr * 2, mx + mr * 2, my + mr * 2,
                        (int) (255 * moonAlpha));
                paint.setColor(0xFFFFF3D0);
                c.drawCircle(mx, my, mr, paint);
                paint.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR));
                c.drawCircle(mx + mr * (ar ? -0.38f : 0.38f), my - mr * 0.12f, mr * 0.86f, paint);
                paint.setXfermode(null);
                c.restoreToCount(layer);
            }

            // The land: a dark skyline with a dome and a minaret, mirrored for Arabic.
            paint.setColor(suhoor ? 0xFF060814 : mix(0xFF2A1B22, 0xFF05060F, Math.max(progress * 0.6f, after)));
            c.drawRect(0, horizon, w, h, paint);
            float bx = ar ? w * 0.78f : w * 0.22f;
            float u = h * 0.012f;
            c.drawRect(bx - 16 * u, horizon - 9 * u, bx + 16 * u, horizon + 1, paint);
            c.drawCircle(bx, horizon - 9 * u, 9 * u, paint);
            c.drawRect(bx - 0.4f * u, horizon - 21 * u, bx + 0.4f * u, horizon - 17 * u, paint);
            // The minaret stands on the outer side, clear of the words in the middle.
            float tx = bx + (ar ? 22 : -22) * u;
            c.drawRect(tx - 1.6f * u, horizon - 26 * u, tx + 1.6f * u, horizon + 1, paint);
            c.drawRect(tx - 2.6f * u, horizon - 20 * u, tx + 2.6f * u, horizon - 18.6f * u, paint);
            c.drawCircle(tx, horizon - 26 * u, 1.8f * u, paint);
            c.drawRect(tx - 0.3f * u, horizon - 30 * u, tx + 0.3f * u, horizon - 26 * u, paint);

            // The words.
            text.setShadowLayer(h * 0.012f, 0, h * 0.004f, 0xAA000000);
            text.setTypeface(tv.lamma.LammaFont.regular(getContext()));
            text.setAlpha(230);
            text.setTextSize(h * 0.045f);
            c.drawText(ar ? "رمضان كريم" : "Ramadan Kareem", w / 2, h * 0.13f, text);
            text.setAlpha(255);
            if (!arrived) {
                text.setTextSize(h * 0.062f);
                c.drawText(ar ? (suhoor ? "باقي على الإمساك" : "باقي على الإفطار")
                        : (suhoor ? "Until Fajr" : "Until iftar"), w / 2, h * 0.30f, text);
                long seconds = (left + 999) / 1000;
                text.setTypeface(tv.lamma.LammaFont.light(getContext()));
                text.setTextSize(h * 0.26f);
                c.drawText(String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60), w / 2, h * 0.56f, text);
                text.setTypeface(tv.lamma.LammaFont.regular(getContext()));
                text.setTextSize(h * 0.044f);
                text.setAlpha(225);
                c.drawText(ar ? (suhoor ? "تسحّروا فإن في السحور بركة" : "اللهم لك صمت، وعلى رزقك أفطرت")
                                : (suhoor ? "Take suhoor, for in it there is blessing"
                                : "O Allah, for You I fasted and with Your provision I break my fast"),
                        w / 2, h * 0.68f, text);
            } else {
                text.setTypeface(tv.lamma.LammaFont.bold(getContext()));
                text.setTextSize(h * 0.13f);
                c.drawText(ar ? (suhoor ? "حان وقت الإمساك" : "حان وقت الإفطار")
                        : (suhoor ? "Time to stop eating" : "Time to break the fast"), w / 2, h * 0.46f, text);
                text.setTypeface(tv.lamma.LammaFont.regular(getContext()));
                text.setTextSize(h * 0.05f);
                text.setAlpha(235);
                c.drawText(ar ? (suhoor ? "نويت صوم غدٍ من شهر رمضان" : "ذهب الظمأ وابتلّت العروق وثبت الأجر إن شاء الله")
                                : (suhoor ? "May your fast be accepted"
                                : "The thirst is gone and the reward is certain, God willing"),
                        w / 2, h * 0.60f, text);
                text.setTextSize(h * 0.04f);
                text.setAlpha(210);
                c.drawText(ar ? (suhoor ? "صومًا مقبولًا · من لمّة" : "صومًا مقبولًا وإفطارًا شهيًا · من لمّة")
                        : "From Lamma, to your family", w / 2,
                        h * 0.69f, text);
            }
            text.setAlpha(215);
            text.setTextSize(h * 0.034f);
            text.clearShadowLayer();
            c.drawText(timeLine, w / 2, h * 0.93f, text);
        }
    }
}
