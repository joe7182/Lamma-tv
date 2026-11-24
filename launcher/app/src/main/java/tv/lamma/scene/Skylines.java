package tv.lamma.scene;

import android.graphics.Path;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The skyline of each of Lamma's ten countries, as shapes on SceneView's 1920 by 1080 canvas: a far layer
 * (hills, the distant city), a middle layer (the landmarks), a near layer (palms, boats, rocks), the
 * windows that light up at night, and a few parts that keep a colour of their own by day.
 *
 * These are drawings of well-known public landmarks, simplified to silhouettes. Heights are in canvas
 * units above the ground line; x is the centre of a shape unless a name says otherwise.
 */
final class Skylines {

    private static final float B = SceneView.B, W = SceneView.W;

    /** A shape with a colour of its own: an accent by day, or a glow by night. */
    static final class Tinted {
        final Path path;
        final int color;
        final float strength;

        Tinted(Path path, int color, float strength) {
            this.path = path;
            this.color = color;
            this.strength = strength;
        }
    }

    static final class Scene {
        final Path far = new Path(), mid = new Path(), near = new Path();
        final List<Tinted> farAccents = new ArrayList<>(), accents = new ArrayList<>(), glows = new ArrayList<>();
        final List<Float> lightList = new ArrayList<>();
        float[] lights = new float[0];
        boolean water;
        int tint;
        float tintStrength;
        String captionAr = "", captionEn = "";
        final Random random;

        Scene(long seed) {
            random = new Random(seed);
        }

        String caption(boolean arabic) {
            return arabic ? captionAr : captionEn;
        }

        Scene caption(String arabic, String english) {
            captionAr = arabic;
            captionEn = english;
            return this;
        }

        Path accent(int color, float strength) {
            Path p = new Path();
            accents.add(new Tinted(p, color, strength));
            return p;
        }

        Path farAccent(int color, float strength) {
            Path p = new Path();
            farAccents.add(new Tinted(p, color, strength));
            return p;
        }

        Path glow(int color, float strength) {
            Path p = new Path();
            glows.add(new Tinted(p, color, strength));
            return p;
        }

        void light(float x, float y, float w, float h) {
            lightList.add(x);
            lightList.add(y);
            lightList.add(w);
            lightList.add(h);
            lightList.add(random.nextFloat() * 6.28f);
        }

        /** Scattered lit windows inside a box, in neat columns. */
        void windows(float left, float top, float right, float bottom, float density) {
            for (float x = left + 6; x + 5 <= right - 4; x += 12) {
                for (float y = top + 8; y + 7 <= bottom - 6; y += 15) {
                    if (random.nextFloat() < density) light(x, y, 5, 7);
                }
            }
        }

        Scene done() {
            lights = new float[lightList.size()];
            for (int i = 0; i < lights.length; i++) lights[i] = lightList.get(i);
            return this;
        }
    }

    private Skylines() {
    }

    static Scene of(String country) {
        switch (country == null ? "" : country) {
            case "IQ": return iraq();
            case "AE": return emirates();
            case "OM": return oman();
            case "SA": return saudi();
            case "JO": return jordan();
            case "LB": return lebanon();
            case "SY": return syria();
            case "BH": return bahrain();
            case "QA": return qatar();
            case "KW": return kuwait();
            default: return desert();
        }
    }

    // ---- Shapes ------------------------------------------------------------------------------------

    /** A box standing on the ground. */
    private static void box(Path p, float cx, float w, float h) {
        p.addRect(cx - w / 2, B - h, cx + w / 2, B + 2, Path.Direction.CW);
    }

    private static void slab(Path p, float left, float top, float right, float bottom) {
        p.addRect(left, top, right, bottom, Path.Direction.CW);
    }

    /** A round dome sitting on {@code baseY}. */
    private static void dome(Path p, float cx, float baseY, float w, float h) {
        p.moveTo(cx - w / 2, baseY);
        p.arcTo(new RectF(cx - w / 2, baseY - h, cx + w / 2, baseY + h), 180, 180);
        p.close();
    }

    /** A pointed dome, the bulb of mosques from Baghdad to Muscat. */
    private static void onion(Path p, float cx, float baseY, float w, float h) {
        p.moveTo(cx - w * 0.44f, baseY);
        p.cubicTo(cx - w * 0.66f, baseY - h * 0.50f, cx - w * 0.20f, baseY - h * 0.74f, cx, baseY - h);
        p.cubicTo(cx + w * 0.20f, baseY - h * 0.74f, cx + w * 0.66f, baseY - h * 0.50f, cx + w * 0.44f, baseY);
        p.close();
    }

    private static void triangle(Path p, float cx, float baseY, float w, float h) {
        p.moveTo(cx - w / 2, baseY);
        p.lineTo(cx, baseY - h);
        p.lineTo(cx + w / 2, baseY);
        p.close();
    }

    /** A slim minaret with one balcony and a pointed cap. */
    private static void minaret(Path p, float cx, float w, float h) {
        box(p, cx, w, h * 0.70f);
        slab(p, cx - w * 0.95f, B - h * 0.72f, cx + w * 0.95f, B - h * 0.69f);
        slab(p, cx - w * 0.34f, B - h * 0.88f, cx + w * 0.34f, B - h * 0.70f);
        triangle(p, cx, B - h * 0.88f, w * 0.86f, h * 0.12f);
    }

    /** A row of city blocks of mixed heights between two x's, with their windows. */
    private static void blocks(Scene s, Path p, float from, float to, float low, float high, float lit) {
        float x = from;
        while (x < to) {
            float w = 34 + s.random.nextFloat() * 56;
            float h = low + (float) Math.pow(s.random.nextFloat(), 1.6) * (high - low);
            slab(p, x, B - h, x + w, B + 2);
            if (lit > 0) s.windows(x, B - h, x + w, B, lit);
            x += w + s.random.nextFloat() * 8;
        }
    }

    /** Rolling ground or soft hills through the given heights, evenly spaced from x0 to x1. */
    private static void ridge(Path p, float x0, float x1, float[] heights, float bottom) {
        float step = (x1 - x0) / (heights.length - 1);
        p.moveTo(x0, bottom);
        p.lineTo(x0, B - heights[0]);
        for (int i = 1; i < heights.length; i++) {
            float px = x0 + step * (i - 1), x = x0 + step * i;
            p.cubicTo(px + step / 2, B - heights[i - 1], x - step / 2, B - heights[i], x, B - heights[i]);
        }
        p.lineTo(x1, bottom);
        p.close();
    }

    /** Sharp mountains: straight lines through the heights. */
    private static void crags(Path p, float x0, float x1, float[] heights) {
        float step = (x1 - x0) / (heights.length - 1);
        p.moveTo(x0, B + 2);
        for (int i = 0; i < heights.length; i++) p.lineTo(x0 + step * i, B - heights[i]);
        p.lineTo(x1, B + 2);
        p.close();
    }

    /** A date palm rooted at (x, baseY), leaning by {@code lean} canvas units at the crown. */
    private static void palm(Path into, float x, float baseY, float h, float lean) {
        Path p = new Path();
        float tx = x + lean, ty = baseY - h, tw = Math.max(5, h * 0.035f);
        float r = h * 0.42f;
        float[] angles = {-168, -138, -108, -72, -42, -12, 18, 162};
        for (float a : angles) {
            double rad = Math.toRadians(a);
            float ex = tx + (float) Math.cos(rad) * r, ey = ty + (float) Math.sin(rad) * r * 0.62f + r * 0.30f;
            float mx = tx + (float) Math.cos(rad) * r * 0.55f, my = ty + (float) Math.sin(rad) * r * 0.62f - r * 0.16f;
            p.moveTo(tx, ty);
            p.quadTo(mx, my - r * 0.10f, ex, ey);
            p.quadTo(mx, my + r * 0.16f, tx, ty + r * 0.05f);
            p.close();
            Path frond = new Path();
            frond.moveTo(tx, ty);
            frond.quadTo(mx, my - r * 0.10f, ex, ey);
            frond.quadTo(mx, my + r * 0.16f, tx, ty + r * 0.05f);
            frond.close();
            into.op(frond, Path.Op.UNION);
        }
        Path trunk = new Path();
        trunk.moveTo(x - tw, baseY);
        trunk.quadTo(x - tw + lean * 0.2f, baseY - h * 0.55f, tx - tw * 0.6f, ty);
        trunk.lineTo(tx + tw * 0.6f, ty);
        trunk.quadTo(x + tw + lean * 0.2f, baseY - h * 0.55f, x + tw, baseY);
        trunk.close();
        into.op(trunk, Path.Op.UNION);
    }

    /** A dhow under sail, its hull sitting on the water line; {@code size} 1 is about 150 wide. */
    private static void dhow(Path p, float x, float waterY, float size) {
        float s = size;
        p.moveTo(x - 78 * s, waterY - 14 * s);
        p.quadTo(x - 50 * s, waterY + 12 * s, x, waterY + 12 * s);
        p.quadTo(x + 56 * s, waterY + 12 * s, x + 92 * s, waterY - 26 * s);
        p.lineTo(x + 60 * s, waterY - 12 * s);
        p.lineTo(x - 60 * s, waterY - 10 * s);
        p.close();
        slab(p, x - 6 * s, waterY - 120 * s, x - 2 * s, waterY - 10 * s);
        p.moveTo(x - 62 * s, waterY - 22 * s);
        p.quadTo(x - 10 * s, waterY - 70 * s, x + 66 * s, waterY - 128 * s);
        p.quadTo(x + 30 * s, waterY - 50 * s, x + 44 * s, waterY - 20 * s);
        p.close();
    }

    private static Scene base(long seed, boolean water) {
        Scene s = new Scene(seed);
        s.water = water;
        return s;
    }

    // ---- The ten countries -------------------------------------------------------------------------

    /** Baghdad on the Tigris: the Malwiya's spiral, the split dome of the Martyr's Monument, golden domes, palms. */
    private static Scene iraq() {
        Scene s = base(1, true).caption("العراق · الملوية ونصب الشهيد على دجلة", "Iraq · the Malwiya and the Martyr's Monument");
        blocks(s, s.far, 0, 760, 24, 86, 0.16f);
        blocks(s, s.far, 760, W, 30, 120, 0.18f);

        // The Malwiya: a spiral ramp, drawn as tapering tiers with a slanted top to each.
        float mx = 1500, bottom = B, width = 250;
        for (int i = 0; i < 6; i++) {
            float h = 60 - i * 3, next = width - 34;
            s.mid.moveTo(mx - width / 2, bottom);
            s.mid.lineTo(mx - next / 2 - 4, bottom - h);
            s.mid.lineTo(mx + next / 2 + 4, bottom - h + 12);
            s.mid.lineTo(mx + width / 2, bottom + 2);
            s.mid.close();
            bottom -= h - 6;
            width = next;
        }
        slab(s.mid, mx - 20, bottom - 34, mx + 20, bottom + 8);

        // The Martyr's Monument: one turquoise dome split in two, the halves slid apart.
        Path shaheed = s.accent(0xFF2FB3C2, 0.85f);
        float sx = 1130, sw = 300, sh = 310;
        Path whole = new Path();
        onion(whole, 0, 0, sw, sh);
        Path left = new Path(), right = new Path();
        left.addRect(-sw, -sh - 10, 0, 10, Path.Direction.CW);
        right.addRect(0, -sh - 10, sw, 10, Path.Direction.CW);
        left.op(whole, Path.Op.INTERSECT);
        right.op(whole, Path.Op.INTERSECT);
        left.offset(sx - 46, B);
        right.offset(sx + 46, B - 26);
        shaheed.addPath(left);
        shaheed.addPath(right);
        s.mid.addPath(left);
        s.mid.addPath(right);
        slab(s.mid, sx - 230, B - 22, sx + 230, B + 2);

        // A shrine: two golden domes and four minarets.
        Path gold = s.accent(0xFFE9B949, 0.9f);
        box(s.mid, 800, 300, 70);
        onion(gold, 740, B - 70, 110, 120);
        onion(gold, 860, B - 70, 110, 120);
        onion(s.mid, 740, B - 70, 110, 120);
        onion(s.mid, 860, B - 70, 110, 120);
        for (float x : new float[]{640, 690, 910, 960}) {
            minaret(s.mid, x, 15, 250);
            minaret(gold, x, 15, 250);
        }
        s.windows(660, B - 62, 940, B - 6, 0.5f);
        Path halo = s.glow(0xFFFFD98A, 0.5f);
        onion(halo, 740, B - 70, 110, 120);
        onion(halo, 860, B - 70, 110, 120);

        palm(s.near, 1770, B + 26, 300, 26);
        palm(s.near, 1850, B + 30, 230, -18);
        palm(s.near, 1690, B + 30, 190, -10);
        palm(s.near, 330, B + 28, 210, 20);
        palm(s.near, 250, B + 30, 160, -12);
        ridge(s.near, 120, 470, new float[]{-40, -14, -4, -12, -40}, B + 44);
        ridge(s.near, 1500, W + 40, new float[]{-62, -30, -8, 0, -6}, B + 64);
        return s.done();
    }

    /** Dubai: Burj Khalifa, the sail of Burj Al Arab, the Emirates Towers and the ring of the Museum of the Future. */
    private static Scene emirates() {
        Scene s = base(2, true).caption("الإمارات · أفق دبي وبرج خليفة", "UAE · the Dubai skyline and Burj Khalifa");
        blocks(s, s.far, 0, 700, 30, 150, 0.22f);
        blocks(s, s.far, 700, W, 70, 260, 0.26f);

        // Burj Khalifa: stepped wings narrowing to a needle.
        float x = 1400;
        float[][] steps = {{116, 0}, {98, 120}, {80, 210}, {62, 290}, {46, 360}, {30, 420}, {16, 468}, {6, 505}};
        for (int i = 0; i < steps.length; i++) {
            float top = i + 1 < steps.length ? steps[i + 1][1] : 560;
            slab(s.mid, x - steps[i][0] / 2, B - top, x + steps[i][0] / 2, B - steps[i][1] + 2);
        }
        slab(s.mid, x - 1.5f, B - 590, x + 1.5f, B - 556);
        for (int i = 0; i < 5; i++) s.windows(x - steps[i][0] / 2, B - steps[i + 1][1], x + steps[i][0] / 2, B - steps[i][1], 0.5f);

        // Burj Al Arab: a mast and a full sail.
        float a = 1030;
        s.mid.moveTo(a - 12, B + 2);
        s.mid.lineTo(a - 8, B - 330);
        s.mid.lineTo(a, B - 372);
        s.mid.quadTo(a + 190, B - 190, a + 128, B + 2);
        s.mid.close();
        slab(s.mid, a - 54, B - 268, a - 6, B - 260);
        Path sail = s.accent(0xFFEAF6FF, 0.55f);
        sail.moveTo(a + 4, B - 340);
        sail.quadTo(a + 162, B - 190, a + 112, B - 8);
        sail.lineTo(a + 4, B - 8);
        sail.close();
        Path sailGlow = s.glow(0xFF7FD6FF, 0.32f);
        sailGlow.addPath(sail);

        // The Emirates Towers: two blades with slanted tops.
        for (float[] t : new float[][]{{1640, 68, 330}, {1730, 60, 286}}) {
            s.mid.moveTo(t[0] - t[1] / 2, B + 2);
            s.mid.lineTo(t[0] - t[1] / 2, B - t[2] + 70);
            s.mid.lineTo(t[0] + t[1] / 2, B - t[2]);
            s.mid.lineTo(t[0] + t[1] / 2, B + 2);
            s.mid.close();
            slab(s.mid, t[0] + t[1] / 2 - 3, B - t[2] - 44, t[0] + t[1] / 2, B - t[2] + 2);
            s.windows(t[0] - t[1] / 2, B - t[2] + 76, t[0] + t[1] / 2, B, 0.45f);
        }

        // The Museum of the Future: a leaning ring.
        Path ring = new Path();
        ring.setFillType(Path.FillType.EVEN_ODD);
        ring.addOval(new RectF(770, B - 150, 900, B - 44), Path.Direction.CW);
        ring.addOval(new RectF(812, B - 122, 866, B - 78), Path.Direction.CW);
        s.accents.add(new Tinted(ring, 0xFFD9E2EC, 0.4f));
        s.glows.add(new Tinted(ring, 0xFFBFE4FF, 0.18f));
        box(s.mid, 832, 150, 40);

        dhow(s.near, 400, B + 6, 0.8f);
        return s.done();
    }

    /** Muscat: the Hajar mountains behind the Grand Mosque, a fort on its rock and the incense burner of Riyam. */
    private static Scene oman() {
        Scene s = base(3, true).caption("عُمان · مسقط بين جبال الحجر والبحر", "Oman · Muscat between the Hajar mountains and the sea");
        s.tint = 0xFFB98A5E;
        s.tintStrength = 0.45f;
        crags(s.far, -20, W + 20, new float[]{150, 210, 170, 260, 200, 300, 230, 330, 250, 360, 280, 330, 380, 300, 340,
                260, 310, 240, 290, 210});
        // A lower, nearer range.
        Path range = s.farAccent(0xFF8A6548, 0.5f);
        crags(range, -20, W + 20, new float[]{60, 110, 80, 140, 100, 160, 120, 180, 130, 170, 110, 150, 190, 140, 170, 120,
                150, 110, 130, 90});

        // Sultan Qaboos Grand Mosque: a great dome over a long hall, one tall minaret and four lesser ones.
        float x = 1180;
        box(s.mid, x, 430, 76);
        box(s.mid, x, 190, 128);
        Path domeGold = s.accent(0xFFD9A84A, 0.8f);
        onion(domeGold, x, B - 128, 150, 150);
        onion(s.mid, x, B - 128, 150, 150);
        minaret(s.mid, x + 250, 22, 400);
        for (float m : new float[]{x - 215, x - 150, x + 150, x + 215}) minaret(s.mid, m, 13, 210);
        Path stone = s.accent(0xFFE9DCC4, 0.45f);
        box(stone, x, 430, 76);
        minaret(stone, x + 250, 22, 400);
        for (float w = x - 196; w < x + 200; w += 28) s.light(w, B - 56, 12, 38);
        Path halo = s.glow(0xFFFFD98A, 0.45f);
        onion(halo, x, B - 128, 150, 150);

        // Mutrah fort on its rock.
        float fx = 1690;
        ridge(s.mid, fx - 210, fx + 220, new float[]{0, 90, 150, 170, 120, 40, 0}, B + 2);
        slab(s.mid, fx - 110, B - 214, fx + 60, B - 160);
        for (float tx : new float[]{fx - 110, fx - 20, fx + 60}) {
            slab(s.mid, tx - 22, B - 250, tx + 22, B - 160);
            for (float c = tx - 22; c < tx + 20; c += 16) slab(s.mid, c, B - 262, c + 9, B - 250);
        }
        s.light(fx - 30, B - 200, 8, 12);
        s.light(fx + 50, B - 232, 8, 12);

        // The Riyam incense burner on a low hill.
        float rx = 820;
        ridge(s.mid, rx - 170, rx + 170, new float[]{0, 50, 80, 50, 0}, B + 2);
        slab(s.mid, rx - 9, B - 150, rx + 9, B - 76);
        Path burner = s.accent(0xFFF4EDE0, 0.7f);
        dome(burner, rx, B - 150, 96, 30);
        dome(burner, rx, B - 176, 70, 44);
        slab(burner, rx - 48, B - 152, rx + 48, B - 146);
        s.mid.addPath(burner);
        s.glows.add(new Tinted(burner, 0xFFFFE9B0, 0.4f));

        dhow(s.near, 380, B + 8, 0.95f);
        return s.done();
    }

    /** Riyadh: the Kingdom Centre's arch, Al Faisaliah's needle, the towers of the financial district, dunes and palms. */
    private static Scene saudi() {
        Scene s = base(4, false).caption("السعودية · الرياض ومركز المملكة", "Saudi Arabia · Riyadh and the Kingdom Centre");
        s.tint = 0xFFC9A16B;
        s.tintStrength = 0.25f;
        blocks(s, s.far, 0, 760, 30, 110, 0.2f);
        blocks(s, s.far, 760, W, 50, 210, 0.24f);

        // Kingdom Centre: a tower whose top opens in a wide parabola under a skybridge.
        float x = 1390, h = 520, w = 156;
        s.mid.moveTo(x - w / 2, B + 2);
        s.mid.cubicTo(x - w / 2 - 14, B - h * 0.5f, x - w / 2, B - h * 0.9f, x - w / 2 + 8, B - h);
        s.mid.lineTo(x - w / 2 + 22, B - h);
        s.mid.quadTo(x - 46, B - 318, x, B - 318);
        s.mid.quadTo(x + 46, B - 318, x + w / 2 - 22, B - h);
        s.mid.lineTo(x + w / 2 - 8, B - h);
        s.mid.cubicTo(x + w / 2, B - h * 0.9f, x + w / 2 + 14, B - h * 0.5f, x + w / 2, B + 2);
        s.mid.close();
        slab(s.mid, x - w / 2 + 10, B - h - 2, x + w / 2 - 10, B - h + 10);
        s.windows(x - w / 2 + 6, B - 300, x + w / 2 - 6, B, 0.5f);
        Path arch = s.glow(0xFF7BE0C8, 0.9f);
        arch.moveTo(x - w / 2 + 22, B - h + 8);
        arch.quadTo(x - 46, B - 318, x, B - 318);
        arch.quadTo(x + 46, B - 318, x + w / 2 - 22, B - h + 8);
        arch.lineTo(x + w / 2 - 28, B - h + 8);
        arch.quadTo(x + 42, B - 326, x, B - 326);
        arch.quadTo(x - 42, B - 326, x - w / 2 + 28, B - h + 8);
        arch.close();
        slab(arch, x - w / 2 + 10, B - h, x + w / 2 - 10, B - h + 4);

        // Al Faisaliah: a slender pyramid holding a golden sphere.
        float f = 1120;
        triangle(s.mid, f, B + 2, 136, 410);
        slab(s.mid, f - 1.5f, B - 452, f + 1.5f, B - 404);
        Path ball = s.accent(0xFFE9B949, 0.95f);
        ball.addCircle(f, B - 318, 24, Path.Direction.CW);
        s.mid.addCircle(f, B - 318, 24, Path.Direction.CW);
        s.glows.add(new Tinted(ball, 0xFFFFD98A, 0.8f));
        s.windows(f - 44, B - 220, f + 44, B, 0.35f);

        // Two towers of the financial district: faceted, with cut tops.
        for (float[] t : new float[][]{{1640, 90, 380}, {1760, 74, 300}, {900, 80, 250}}) {
            s.mid.moveTo(t[0] - t[1] / 2, B + 2);
            s.mid.lineTo(t[0] - t[1] / 2 + 8, B - t[2] + 46);
            s.mid.lineTo(t[0] + 6, B - t[2]);
            s.mid.lineTo(t[0] + t[1] / 2, B - t[2] + 28);
            s.mid.lineTo(t[0] + t[1] / 2 - 4, B + 2);
            s.mid.close();
            s.windows(t[0] - t[1] / 2 + 8, B - t[2] + 54, t[0] + t[1] / 2 - 6, B, 0.45f);
        }

        ridge(s.near, -40, W + 40, new float[]{-10, 26, 6, -18, 4, 30, 12, -14, 10, 34, 8}, H());
        palm(s.near, 1840, B + 6, 250, -22);
        palm(s.near, 1780, B + 12, 180, 14);
        palm(s.near, 300, B - 6, 190, 16);
        return s.done();
    }

    private static float H() {
        return SceneView.H + 4;
    }

    /** Petra: the Treasury cut into a rose cliff, with the table mountains of Wadi Rum beyond. */
    private static Scene jordan() {
        Scene s = base(5, false).caption("الأردن · خزنة البتراء وجبال رم", "Jordan · the Treasury at Petra and Wadi Rum");
        s.tint = 0xFFC8694A;
        s.tintStrength = 0.6f;
        // Wadi Rum: flat-topped rock, far away.
        for (float[] m : new float[][]{{120, 260, 150}, {420, 200, 110}, {690, 320, 190}, {960, 180, 120}}) {
            s.far.moveTo(m[0] - m[1] / 2 - 50, B + 2);
            s.far.lineTo(m[0] - m[1] / 2, B - m[2] * 0.72f);
            s.far.lineTo(m[0] - m[1] / 2 + 26, B - m[2]);
            s.far.lineTo(m[0] + m[1] / 2 - 34, B - m[2] + 8);
            s.far.lineTo(m[0] + m[1] / 2, B - m[2] * 0.62f);
            s.far.lineTo(m[0] + m[1] / 2 + 60, B + 2);
            s.far.close();
        }
        ridge(s.far, -20, W + 20, new float[]{30, 50, 36, 60, 40, 70, 50, 80}, B + 2);

        // The cliff, rising to the right.
        s.mid.moveTo(1060, B + 2);
        s.mid.lineTo(1100, B - 150);
        s.mid.lineTo(1150, B - 190);
        s.mid.lineTo(1190, B - 330);
        s.mid.lineTo(1260, B - 380);
        s.mid.lineTo(1300, B - 470);
        s.mid.lineTo(1480, B - 500);
        s.mid.lineTo(1560, B - 470);
        s.mid.lineTo(1700, B - 520);
        s.mid.lineTo(1800, B - 440);
        s.mid.lineTo(W + 20, B - 470);
        s.mid.lineTo(W + 20, B + 2);
        s.mid.close();

        // The Treasury: six columns and a pediment below; above, a round tholos between two half pediments.
        Path face = s.accent(0xFFF0A27E, 0.9f);
        float x = 1500, base = B - 4;
        slab(face, x - 150, base - 12, x + 150, base);
        for (int i = 0; i < 6; i++) slab(face, x - 138 + i * 52.4f, base - 150, x - 138 + i * 52.4f + 14, base - 12);
        slab(face, x - 150, base - 172, x + 150, base - 150);
        triangle(face, x, base - 172, 216, 44);
        slab(face, x - 150, base - 236, x + 150, base - 222);
        for (float cxx : new float[]{x - 128, x - 86, x + 72, x + 114}) slab(face, cxx, base - 330, cxx + 13, base - 236);
        slab(face, x - 150, base - 346, x - 60, base - 330);
        slab(face, x + 60, base - 346, x + 150, base - 330);
        face.moveTo(x - 150, base - 346);
        face.lineTo(x - 60, base - 382);
        face.lineTo(x - 60, base - 346);
        face.close();
        face.moveTo(x + 150, base - 346);
        face.lineTo(x + 60, base - 382);
        face.lineTo(x + 60, base - 346);
        face.close();
        for (float cxx : new float[]{x - 34, x - 6, x + 22}) slab(face, cxx, base - 330, cxx + 11, base - 236);
        slab(face, x - 44, base - 346, x + 44, base - 330);
        triangle(face, x, base - 346, 96, 54);
        slab(face, x - 5, base - 420, x + 5, base - 396);
        Path candle = s.glow(0xFFFFB86B, 0.75f);
        candle.addPath(face);
        // Candles on the sand in front of it, as on Petra by Night.
        for (int i = 0; i < 46; i++) {
            s.light(1180 + s.random.nextFloat() * 620, B + 18 + s.random.nextFloat() * 70, 4, 5);
        }

        ridge(s.near, -40, W + 40, new float[]{0, 22, 6, -10, 8, 20, 30, 12, 26}, H());
        // Boulders in the foreground.
        ridge(s.near, 60, 420, new float[]{0, 70, 110, 60, 0}, B + 40);
        ridge(s.near, 1780, W + 60, new float[]{0, 90, 150, 120}, B + 40);
        return s.done();
    }

    /** Beirut: the Pigeon Rocks in the sea, snow on Mount Lebanon, and a cedar. */
    private static Scene lebanon() {
        Scene s = base(6, true).caption("لبنان · صخرة الروشة وجبل صنّين", "Lebanon · the Pigeon Rocks and Mount Sannine");
        ridge(s.far, -20, W + 20, new float[]{120, 190, 260, 330, 290, 360, 300, 240, 280, 200, 150}, B + 2);
        // Snow on the highest shoulders.
        Path snow = s.farAccent(0xFFFFFFFF, 0.95f);
        Path snowLine = new Path();
        snowLine.moveTo(-40, -40);
        snowLine.lineTo(W + 40, -40);
        snowLine.lineTo(W + 40, B - 300);
        for (float sx = W + 40; sx > -40; sx -= 46) {
            snowLine.lineTo(sx - 23, B - 300 + ((int) (sx / 46) % 2 == 0 ? 26 : 8));
            snowLine.lineTo(sx - 46, B - 300);
        }
        snowLine.close();
        snow.addPath(s.far);
        snow.op(snowLine, Path.Op.INTERSECT);
        // The city on the slope, lit at night.
        blocks(s, s.far, 0, 900, 24, 96, 0.3f);
        for (int i = 0; i < 90; i++) {
            float lx = s.random.nextFloat() * 1080;
            s.light(lx, B - 30 - s.random.nextFloat() * 170, 3, 3);
        }

        // The great rock with its arch, and the stack beside it.
        Path rock = new Path();
        rock.moveTo(1160, B + 40);
        rock.lineTo(1150, B - 120);
        rock.lineTo(1186, B - 214);
        rock.lineTo(1260, B - 250);
        rock.lineTo(1372, B - 236);
        rock.lineTo(1430, B - 176);
        rock.lineTo(1446, B + 40);
        rock.close();
        Path hole = new Path();
        hole.moveTo(1238, B + 40);
        hole.lineTo(1244, B - 70);
        hole.quadTo(1300, B - 140, 1352, B - 76);
        hole.lineTo(1360, B + 40);
        hole.close();
        rock.op(hole, Path.Op.DIFFERENCE);
        s.mid.addPath(rock);
        s.mid.moveTo(1500, B + 40);
        s.mid.lineTo(1506, B - 150);
        s.mid.lineTo(1540, B - 196);
        s.mid.lineTo(1596, B - 176);
        s.mid.lineTo(1612, B + 40);
        s.mid.close();
        Path lime = s.accent(0xFFE8D9B8, 0.5f);
        lime.addPath(rock);
        // Green on top of the rocks.
        Path scrub = s.accent(0xFF4F8A4A, 0.7f);
        scrub.addRect(1100, B - 300, 1500, B - 206, Path.Direction.CW);
        scrub.op(rock, Path.Op.INTERSECT);

        // A cedar: a straight trunk and wide flat tiers.
        float x = 1790;
        Path cedar = s.near;
        slab(cedar, x - 9, B - 300, x + 9, B + 60);
        float[][] tiers = {{300, 60}, {252, 120}, {200, 170}, {146, 214}, {92, 250}};
        for (float[] tier : tiers) {
            float y = B - tier[0] + 12, half = tier[1];
            cedar.moveTo(x - half, y + 8);
            cedar.quadTo(x - half * 0.5f, y - 22, x, y - 14);
            cedar.quadTo(x + half * 0.5f, y - 22, x + half, y + 8);
            cedar.quadTo(x + half * 0.4f, y + 16, x, y + 12);
            cedar.quadTo(x - half * 0.4f, y + 16, x - half, y + 8);
            cedar.close();
        }
        ridge(s.near, 1480, W + 40, new float[]{-72, -30, 0, 14, 8}, B + 74);
        return s.done();
    }

    /** Damascus: the Umayyad Mosque with its three minarets under Mount Qasioun. */
    private static Scene syria() {
        Scene s = base(7, false).caption("سوريا · الجامع الأموي وجبل قاسيون", "Syria · the Umayyad Mosque and Mount Qasioun");
        ridge(s.far, -20, W + 20, new float[]{150, 210, 280, 330, 350, 320, 300, 260, 230, 180, 140}, B + 2);
        // The houses climbing Qasioun, a field of lights after dark.
        for (int i = 0; i < 260; i++) {
            float lx = s.random.nextFloat() * W, up = s.random.nextFloat();
            s.light(lx, B - 20 - up * up * 250, 3, 3);
        }
        blocks(s, s.far, 0, W, 20, 70, 0.2f);

        // The prayer hall, its gabled transept and dome.
        float x = 1260;
        box(s.mid, x, 720, 96);
        slab(s.mid, x - 360, B - 118, x + 360, B - 94);
        box(s.mid, x, 170, 190);
        triangle(s.mid, x, B - 190, 190, 48);
        box(s.mid, x, 120, 250);
        Path lead = s.accent(0xFF8FA3A8, 0.7f);
        dome(lead, x, B - 250, 124, 74);
        dome(s.mid, x, B - 250, 124, 74);
        Path mosaic = s.accent(0xFFE9B949, 0.45f);
        box(mosaic, x, 150, 176);
        triangle(mosaic, x, B - 176, 150, 36);
        for (float a = x - 330; a < x + 330; a += 44) {
            if (Math.abs(a + 14 - x) < 100) continue;
            s.light(a, B - 74, 26, 56);
        }
        s.light(x - 40, B - 150, 22, 60);
        s.light(x + 18, B - 150, 22, 60);

        // The Minaret of the Bride (square), of Jesus (slim and pointed) and of Qaitbay (with balconies).
        float bride = x - 40;
        slab(s.mid, bride - 250 - 22, B - 300, bride - 250 + 22, B + 2);
        slab(s.mid, bride - 250 - 30, B - 310, bride - 250 + 30, B - 298);
        slab(s.mid, bride - 250 - 13, B - 350, bride - 250 + 13, B - 308);
        dome(s.mid, bride - 250, B - 350, 30, 22);
        minaret(s.mid, x + 372, 22, 420);
        float q = x - 372;
        slab(s.mid, q - 18, B - 250, q + 18, B + 2);
        slab(s.mid, q - 28, B - 262, q + 28, B - 250);
        slab(s.mid, q - 14, B - 320, q + 14, B - 262);
        slab(s.mid, q - 22, B - 330, q + 22, B - 320);
        slab(s.mid, q - 9, B - 368, q + 9, B - 330);
        dome(s.mid, q, B - 368, 22, 20);
        Path glow = s.glow(0xFFFFE2A8, 0.4f);
        minaret(glow, x + 372, 22, 420);

        // Old houses and a palm in the courtyard quarter.
        blocks(s, s.near, 0, 520, 10, 40, 0);
        blocks(s, s.near, 1680, W, 14, 56, 0);
        ridge(s.near, -40, W + 40, new float[]{-6, 4, -8, 2, -4, 6, -2}, H());
        palm(s.near, 1830, B + 8, 220, -16);
        return s.done();
    }

    /** Manama: the twin sails of the World Trade Center with their turbines, the Financial Harbour towers, and a dhow. */
    private static Scene bahrain() {
        Scene s = base(8, true).caption("البحرين · مركز التجارة العالمي بالمنامة", "Bahrain · the World Trade Center, Manama");
        blocks(s, s.far, 0, 760, 26, 120, 0.22f);
        blocks(s, s.far, 760, W, 50, 200, 0.26f);

        // The World Trade Center: two sails facing each other, three bridges, a turbine on each.
        float x = 1360;
        for (int side = -1; side <= 1; side += 2) {
            s.mid.moveTo(x + side * 168, B + 2);
            s.mid.quadTo(x + side * 150, B - 300, x + side * 34, B - 500);
            s.mid.lineTo(x + side * 26, B - 500);
            s.mid.quadTo(x + side * 62, B - 250, x + side * 58, B + 2);
            s.mid.close();
        }
        Path glass = s.accent(0xFFBFE4F2, 0.45f);
        for (int side = -1; side <= 1; side += 2) {
            glass.moveTo(x + side * 160, B - 20);
            glass.quadTo(x + side * 144, B - 300, x + side * 40, B - 480);
            glass.quadTo(x + side * 100, B - 300, x + side * 96, B - 20);
            glass.close();
        }
        Path blades = s.accent(0xFFFFFFFF, 0.7f);
        for (float[] b : new float[][]{{150, 62}, {260, 54}, {370, 42}}) {
            slab(s.mid, x - b[1], B - b[0] - 4, x + b[1], B - b[0] + 4);
            for (int k = 0; k < 3; k++) {
                double ang = Math.toRadians(90 + k * 120);
                float ex = x + (float) Math.cos(ang) * 26, ey = B - b[0] - (float) Math.sin(ang) * 26;
                blades.moveTo(x - 2, B - b[0]);
                blades.lineTo(ex, ey);
                blades.lineTo(x + 2, B - b[0]);
                blades.close();
            }
            s.light(x - 3, B - b[0] - 3, 6, 6);
        }
        s.windows(x - 150, B - 240, x - 70, B, 0.4f);
        s.windows(x + 70, B - 240, x + 150, B, 0.4f);

        // The Financial Harbour: two slim towers with slanted crowns, mirrored.
        for (int side = -1; side <= 1; side += 2) {
            float t = 1700 + side * 52;
            s.mid.moveTo(t - 30, B + 2);
            s.mid.lineTo(t - 30, B - (side < 0 ? 330 : 410));
            s.mid.lineTo(t + 30, B - (side < 0 ? 410 : 330));
            s.mid.lineTo(t + 30, B + 2);
            s.mid.close();
            s.windows(t - 30, B - 320, t + 30, B, 0.5f);
        }

        // A hotel like a gate: two piers and a block held between them.
        float f = 1010;
        slab(s.mid, f - 74, B - 310, f - 50, B + 2);
        slab(s.mid, f + 50, B - 310, f + 74, B + 2);
        slab(s.mid, f - 74, B - 310, f + 74, B - 226);
        slab(s.mid, f - 50, B - 120, f + 50, B - 96);
        s.windows(f - 70, B - 306, f + 70, B - 230, 0.6f);

        dhow(s.near, 420, B + 8, 1.0f);
        dhow(s.near, 700, B + 4, 0.5f);
        return s.done();
    }

    /** Doha: the towers of West Bay, the stepped Museum of Islamic Art, the Torch, and dhows on the bay. */
    private static Scene qatar() {
        Scene s = base(9, true).caption("قطر · خليج الدوحة ومتحف الفن الإسلامي", "Qatar · Doha bay and the Museum of Islamic Art");
        blocks(s, s.far, 0, 700, 30, 130, 0.22f);
        blocks(s, s.far, 1040, W, 110, 300, 0.3f);

        // Doha Tower: a cylinder with a rounded tip and a mast.
        float d = 1300;
        slab(s.mid, d - 44, B - 400, d + 44, B + 2);
        dome(s.mid, d, B - 400, 88, 56);
        slab(s.mid, d - 1.5f, B - 520, d + 1.5f, B - 452);
        s.windows(d - 42, B - 396, d + 42, B, 0.5f);
        Path lattice = s.glow(0xFFFFC27A, 0.22f);
        slab(lattice, d - 44, B - 400, d + 44, B);
        dome(lattice, d, B - 400, 88, 56);

        // Tornado Tower: narrow at the waist.
        float t = 1468;
        s.mid.moveTo(t - 56, B + 2);
        s.mid.quadTo(t - 20, B - 170, t - 54, B - 340);
        s.mid.lineTo(t + 54, B - 340);
        s.mid.quadTo(t + 20, B - 170, t + 56, B + 2);
        s.mid.close();
        s.windows(t - 30, B - 330, t + 30, B, 0.5f);

        // The Torch: a stem that opens into a bowl for the flame.
        float a = 1710;
        s.mid.moveTo(a - 22, B + 2);
        s.mid.lineTo(a - 18, B - 280);
        s.mid.quadTo(a - 24, B - 350, a - 50, B - 392);
        s.mid.lineTo(a + 50, B - 392);
        s.mid.quadTo(a + 24, B - 350, a + 18, B - 280);
        s.mid.lineTo(a + 22, B + 2);
        s.mid.close();
        Path flame = s.glow(0xFFFF9A4A, 0.95f);
        flame.moveTo(a - 26, B - 392);
        flame.quadTo(a - 10, B - 440, a + 2, B - 462);
        flame.quadTo(a + 12, B - 430, a + 26, B - 392);
        flame.close();
        Path band = s.glow(0xFF7FD6FF, 0.5f);
        slab(band, a - 19, B - 276, a + 19, B - 30);

        // More West Bay glass: a zig-zag tower and a pointed one.
        float z = 1580;
        s.mid.moveTo(z - 34, B + 2);
        s.mid.lineTo(z - 34, B - 300);
        s.mid.lineTo(z + 34, B - 352);
        s.mid.lineTo(z + 34, B + 2);
        s.mid.close();
        s.windows(z - 34, B - 296, z + 34, B, 0.5f);
        triangle(s.mid, 1180, B + 2, 84, 330);
        s.windows(1160, B - 180, 1200, B, 0.4f);

        // The Museum of Islamic Art: cubes stepping up to a tower with two arched eyes.
        float m = 900;
        Path stoneAccent = s.accent(0xFFF1E6CF, 0.75f);
        float[][] tiers = {{330, 0, 52}, {250, 52, 104}, {176, 104, 152}, {110, 152, 196}, {70, 196, 262}};
        for (float[] tier : tiers) {
            slab(s.mid, m - tier[0] / 2, B - tier[2], m + tier[0] / 2, B - tier[1] + 2);
            slab(stoneAccent, m - tier[0] / 2, B - tier[2], m + tier[0] / 2, B - tier[1] + 2);
        }
        s.light(m - 20, B - 244, 12, 16);
        s.light(m + 8, B - 244, 12, 16);
        s.windows(m - 150, B - 46, m + 150, B - 4, 0.4f);

        dhow(s.near, 400, B + 8, 1.05f);
        dhow(s.near, 640, B + 4, 0.55f);
        return s.done();
    }

    /** Kuwait City: the Kuwait Towers, the Liberation Tower and Al Hamra over the Gulf. */
    private static Scene kuwait() {
        Scene s = base(10, true).caption("الكويت · أبراج الكويت وبرج التحرير", "Kuwait · the Kuwait Towers and the Liberation Tower");
        blocks(s, s.far, 0, 760, 30, 130, 0.22f);
        blocks(s, s.far, 760, W, 60, 230, 0.27f);

        // The Kuwait Towers: needles carrying spheres.
        Path spheres = s.accent(0xFF3FB6C6, 0.9f);
        float x = 1480;
        triangle(s.mid, x, B + 2, 78, 480);
        s.mid.addOval(new RectF(x - 66, B - 286, x + 66, B - 168), Path.Direction.CW);
        spheres.addOval(new RectF(x - 66, B - 286, x + 66, B - 168), Path.Direction.CW);
        s.mid.addOval(new RectF(x - 40, B - 390, x + 40, B - 318), Path.Direction.CW);
        spheres.addOval(new RectF(x - 40, B - 390, x + 40, B - 318), Path.Direction.CW);
        float x2 = x - 200;
        triangle(s.mid, x2, B + 2, 70, 372);
        s.mid.addOval(new RectF(x2 - 62, B - 262, x2 + 62, B - 150), Path.Direction.CW);
        spheres.addOval(new RectF(x2 - 62, B - 262, x2 + 62, B - 150), Path.Direction.CW);
        triangle(s.mid, x + 130, B + 2, 34, 270);
        // The discs that cover the spheres catch the light as small points.
        for (int i = 0; i < 70; i++) {
            double ang = s.random.nextDouble() * Math.PI * 2, rr = Math.sqrt(s.random.nextDouble());
            s.light(x + (float) (Math.cos(ang) * rr * 58), B - 227 + (float) (Math.sin(ang) * rr * 50), 3, 3);
            if (i % 2 == 0) {
                s.light(x2 + (float) (Math.cos(ang) * rr * 54), B - 206 + (float) (Math.sin(ang) * rr * 48), 3, 3);
            }
        }
        Path beam = s.glow(0xFF7FE0EE, 0.3f);
        beam.addOval(new RectF(x - 66, B - 286, x + 66, B - 168), Path.Direction.CW);
        beam.addOval(new RectF(x2 - 62, B - 262, x2 + 62, B - 150), Path.Direction.CW);
        beam.addOval(new RectF(x - 40, B - 390, x + 40, B - 318), Path.Direction.CW);

        // The Liberation Tower: a slim shaft, a wide pod, a second deck and a long mast.
        float l = 1050;
        s.mid.moveTo(l - 20, B + 2);
        s.mid.lineTo(l - 11, B - 330);
        s.mid.lineTo(l + 11, B - 330);
        s.mid.lineTo(l + 20, B + 2);
        s.mid.close();
        s.mid.addOval(new RectF(l - 62, B - 376, l + 62, B - 322), Path.Direction.CW);
        slab(s.mid, l - 12, B - 420, l + 12, B - 370);
        s.mid.addOval(new RectF(l - 34, B - 440, l + 34, B - 412), Path.Direction.CW);
        slab(s.mid, l - 5, B - 500, l + 5, B - 436);
        slab(s.mid, l - 1.5f, B - 560, l + 1.5f, B - 498);
        for (float wx = l - 50; wx < l + 46; wx += 12) s.light(wx, B - 352, 6, 6);
        s.light(l - 2, B - 562, 4, 4);

        // Al Hamra: a tall tower whose top is carved away on one side.
        float h = 1740;
        s.mid.moveTo(h - 46, B + 2);
        s.mid.lineTo(h - 46, B - 300);
        s.mid.quadTo(h - 30, B - 350, h + 46, B - 372);
        s.mid.lineTo(h + 46, B + 2);
        s.mid.close();
        s.windows(h - 44, B - 296, h + 44, B, 0.5f);

        // And a pair of ordinary towers to fill the city.
        box(s.mid, 1170, 60, 250);
        s.windows(1140, B - 250, 1200, B, 0.5f);
        box(s.mid, 880, 70, 210);
        s.windows(845, B - 210, 915, B, 0.5f);

        dhow(s.near, 420, B + 8, 1.0f);
        return s.done();
    }

    /** Before a country is chosen: dunes, palms and a tent under the stars. */
    private static Scene desert() {
        Scene s = base(11, false).caption("", "");
        s.tint = 0xFFC9A16B;
        s.tintStrength = 0.4f;
        ridge(s.far, -20, W + 20, new float[]{60, 110, 80, 150, 120, 200, 150, 230, 170, 120, 90}, B + 2);
        ridge(s.mid, -20, W + 20, new float[]{10, 40, 20, 60, 90, 50, 30, 70, 110, 60, 30}, B + 2);
        // A tent with a fire in front of it.
        float x = 1380;
        s.mid.moveTo(x - 150, B - 40);
        s.mid.lineTo(x - 70, B - 150);
        s.mid.lineTo(x + 60, B - 160);
        s.mid.lineTo(x + 170, B - 46);
        s.mid.close();
        Path fire = s.glow(0xFFFF9A4A, 0.95f);
        triangle(fire, x + 230, B - 40, 22, 34);
        ridge(s.near, -40, W + 40, new float[]{-10, 26, 6, -18, 4, 30, 12, -14, 10, 34, 8}, H());
        palm(s.near, 1700, B + 6, 280, 24);
        palm(s.near, 1790, B + 10, 200, -18);
        palm(s.near, 1620, B + 10, 170, -8);
        return s.done();
    }
}
