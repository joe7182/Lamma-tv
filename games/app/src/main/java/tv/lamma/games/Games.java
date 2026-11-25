package tv.lamma.games;

import android.content.Context;
import android.content.SharedPreferences;

/** The few things the games keep for themselves now that they are an app of their own. */
final class Games {

    static final String SCORES_KEY = "lamma_scores";
    /** "ar" (the default) or "en". The games are Arabic first, whatever language the TV is set to. */
    static final String LANGUAGE_KEY = "lamma_language";

    private Games() {
    }

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("lamma_games", Context.MODE_PRIVATE);
    }

    static boolean arabic(Context context) {
        return !"en".equals(prefs(context).getString(LANGUAGE_KEY, "ar"));
    }
}
