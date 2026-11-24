package tv.lamma;

import android.content.Context;
import android.graphics.Typeface;

import com.gathin.tvhome.R;

/**
 * Lamma's typeface, IBM Plex Sans Arabic (SIL Open Font License, launcher/FONT-LICENSE-IBM-PLEX-ARABIC.txt),
 * for the screens Lamma draws itself. It carries Latin letters and digits too, so one face serves both
 * languages. Loaded once; if a file cannot be read the system face stands in.
 */
public final class LammaFont {

    private static Typeface regular, medium, bold, light;

    private LammaFont() {
    }

    public static Typeface regular(Context context) {
        if (regular == null) regular = load(context, R.font.lamma_plex_regular, Typeface.DEFAULT);
        return regular;
    }

    public static Typeface medium(Context context) {
        if (medium == null) medium = load(context, R.font.lamma_plex_medium, Typeface.DEFAULT_BOLD);
        return medium;
    }

    public static Typeface bold(Context context) {
        if (bold == null) bold = load(context, R.font.lamma_plex_bold, Typeface.DEFAULT_BOLD);
        return bold;
    }

    public static Typeface light(Context context) {
        if (light == null) light = load(context, R.font.lamma_plex_light, Typeface.DEFAULT);
        return light;
    }

    private static Typeface load(Context context, int font, Typeface fallback) {
        try {
            return context.getApplicationContext().getResources().getFont(font);
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
