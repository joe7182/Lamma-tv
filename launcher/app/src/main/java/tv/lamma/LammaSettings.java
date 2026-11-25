package tv.lamma;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.widget.TextView;

import com.gathin.tvhome.R;

import java.util.List;

import tv.lamma.core.Cities;
import tv.lamma.iftar.IftarActivity;

/**
 * Lamma's rows in the launcher's settings page: the city for prayer times, a preview of iftar mode, and
 * the way into the games. The launcher calls {@link #attach} when the page opens and again when the
 * country changes, so the city row always belongs to the chosen country.
 */
public final class LammaSettings {

    private static final int PREVIEW_SECONDS = 20;

    private LammaSettings() {
    }

    private static void showBackdrop(Activity page, TextView row) {
        String choice = Lamma.backdropChoice(page);
        if ("live".equals(choice)) {
            row.setText(R.string.lamma_backdrop_live);
        } else if ("still".equals(choice)) {
            row.setText(R.string.lamma_backdrop_still);
        } else {
            row.setText(page.getString(R.string.lamma_backdrop_auto, page.getString(Lamma.autoBackdropIsLive(page)
                    ? R.string.lamma_backdrop_word_live : R.string.lamma_backdrop_word_still)));
        }
    }

    /** Never throws: if Lamma's rows cannot be set up, the launcher's settings page still opens. */
    public static void attach(Activity page) {
        try {
            attachUnguarded(page);
        } catch (RuntimeException e) {
            // The rows stay as the layout left them.
        }
    }

    private static void attachUnguarded(Activity page) {
        TextView cityRow = page.findViewById(R.id.lammaCityChoice);
        TextView iftarRow = page.findViewById(R.id.lammaIftarPreview);
        TextView dominoRow = page.findViewById(R.id.lammaDominoOpen);
        boolean ar = Lamma.arabic(page);
        String country = Lamma.country(page);
        List<Cities.City> cities = Cities.of(country);
        Cities.City current = Lamma.city(page);
        cityRow.setEnabled(!cities.isEmpty());
        cityRow.setFocusable(!cities.isEmpty());
        cityRow.setAlpha(cities.isEmpty() ? 0.4f : 1f);
        cityRow.setText(current == null ? page.getString(R.string.lamma_choose_city)
                : page.getString(R.string.lamma_current_city, current.name(ar)));
        cityRow.setOnClickListener(v -> {
            String[] labels = new String[cities.size()];
            for (int i = 0; i < labels.length; i++) labels[i] = cities.get(i).name(ar);
            Cities.City now = Lamma.city(page);
            new AlertDialog.Builder(page)
                    .setTitle(R.string.lamma_choose_city)
                    .setSingleChoiceItems(labels, now == null ? -1 : cities.indexOf(now), (dialog, index) -> {
                        Lamma.prefs(page).edit().putString(Lamma.CITY_KEY, cities.get(index).id).apply();
                        cityRow.setText(page.getString(R.string.lamma_current_city, labels[index]));
                        dialog.dismiss();
                    }).show();
        });
        prayerRows(page, ar);
        TextView backdropRow = page.findViewById(R.id.lammaBackdropChoice);
        showBackdrop(page, backdropRow);
        backdropRow.setOnClickListener(v -> {
            // Automatic, then moving, then still, and round again.
            String now = Lamma.backdropChoice(page);
            String next = "auto".equals(now) ? "live" : "live".equals(now) ? "still" : "auto";
            Lamma.prefs(page).edit().putString(Lamma.BACKDROP_KEY, next).apply();
            showBackdrop(page, backdropRow);
        });
        iftarRow.setOnClickListener(v -> page.startActivity(new Intent(page, IftarActivity.class)
                .putExtra(IftarActivity.EXTRA_PREVIEW_SECONDS, PREVIEW_SECONDS)));
        // The games are an app of their own now; the row is there only when that app is installed.
        Intent games = new Intent(Intent.ACTION_MAIN).setClassName("tv.lamma.games", "tv.lamma.games.Domino");
        boolean installed = page.getPackageManager().resolveActivity(games, 0) != null;
        dominoRow.setVisibility(installed ? android.view.View.VISIBLE : android.view.View.GONE);
        dominoRow.setOnClickListener(v -> {
            try {
                page.startActivity(games);
            } catch (RuntimeException e) {
                // Removed since the page opened: nothing to open.
            }
        });
    }

    private static final String[] METHODS = {"auto", "MWL", "UMM_AL_QURA", "EGYPT", "GULF", "KUWAIT", "QATAR",
            "DUBAI", "JORDAN", "JAFARI"};
    private static final String[] METHODS_AR = {"تلقائي (طريقة البلد)", "رابطة العالم الإسلامي", "أم القرى",
            "الهيئة المصرية", "الخليج", "الكويت", "قطر", "دبي", "الأردن", "الجعفري"};
    private static final String[] METHODS_EN = {"Automatic (the country's)", "Muslim World League", "Umm al-Qura",
            "Egyptian Authority", "Gulf", "Kuwait", "Qatar", "Dubai", "Jordan", "Jafari"};
    private static final int[] FIVE = {tv.lamma.core.PrayerTimes.FAJR, tv.lamma.core.PrayerTimes.DHUHR,
            tv.lamma.core.PrayerTimes.ASR, tv.lamma.core.PrayerTimes.MAGHRIB, tv.lamma.core.PrayerTimes.ISHA};
    private static final int MOST_MINUTES = 15;

    /** The three rows about prayer times: the convention, minutes to add, and the Hijri day. */
    private static void prayerRows(Activity page, boolean ar) {
        TextView methodRow = page.findViewById(R.id.lammaMethodChoice);
        TextView offsetsRow = page.findViewById(R.id.lammaOffsetsChoice);
        TextView hijriRow = page.findViewById(R.id.lammaHijriChoice);
        String[] methodLabels = ar ? METHODS_AR : METHODS_EN;
        showMethod(page, methodRow, methodLabels, ar);
        showOffsets(page, offsetsRow, ar);
        showHijri(page, hijriRow, ar);

        methodRow.setOnClickListener(v -> new AlertDialog.Builder(page)
                .setTitle(ar ? "طريقة حساب المواقيت" : "Prayer time method")
                .setSingleChoiceItems(methodLabels, methodIndex(page), (dialog, index) -> {
                    Lamma.prefs(page).edit().putString(Lamma.METHOD_KEY, METHODS[index]).apply();
                    showMethod(page, methodRow, methodLabels, ar);
                    dialog.dismiss();
                }).show());

        offsetsRow.setOnClickListener(v -> {
            int[] offsets = Lamma.offsets(page);
            String[] prayers = new String[5];
            for (int i = 0; i < 5; i++) prayers[i] = Lamma.prayerName(page, FIVE[i]) + "  " + signed(offsets[i]);
            new AlertDialog.Builder(page)
                    .setTitle(ar ? "أي صلاة تعدّل؟" : "Which prayer?")
                    .setItems(prayers, (dialog, prayer) -> {
                        String[] minutes = new String[2 * MOST_MINUTES + 1];
                        for (int i = 0; i < minutes.length; i++) {
                            int m = i - MOST_MINUTES;
                            minutes[i] = m == 0 ? (ar ? "بلا تعديل" : "No change")
                                    : signed(m) + (ar ? " دقيقة" : " min");
                        }
                        new AlertDialog.Builder(page)
                                .setTitle(Lamma.prayerName(page, FIVE[prayer]))
                                .setSingleChoiceItems(minutes, clamp(offsets[prayer]) + MOST_MINUTES, (inner, index) -> {
                                    int[] now = Lamma.offsets(page);
                                    now[prayer] = index - MOST_MINUTES;
                                    Lamma.prefs(page).edit().putString(Lamma.OFFSETS_KEY,
                                            now[0] + "," + now[1] + "," + now[2] + "," + now[3] + "," + now[4]).apply();
                                    showOffsets(page, offsetsRow, ar);
                                    inner.dismiss();
                                }).show();
                    }).show();
        });

        hijriRow.setOnClickListener(v -> {
            // As the calendar, then a day ahead, then a day behind, and round again.
            int now = Lamma.hijriShift(page);
            Lamma.prefs(page).edit().putInt(Lamma.HIJRI_KEY, now == 0 ? 1 : now == 1 ? -1 : 0).apply();
            showHijri(page, hijriRow, ar);
        });
    }

    private static int clamp(int minutes) {
        return Math.max(-MOST_MINUTES, Math.min(MOST_MINUTES, minutes));
    }

    private static String signed(int minutes) {
        // Left-to-right mark first, so the sign stays in front of the number in an Arabic line.
        return minutes == 0 ? "0" : "\u200E" + (minutes > 0 ? "+" : "\u2212") + Math.abs(minutes);
    }

    private static int methodIndex(Activity page) {
        String saved = Lamma.prefs(page).getString(Lamma.METHOD_KEY, "auto");
        for (int i = 0; i < METHODS.length; i++) if (METHODS[i].equals(saved)) return i;
        return 0;
    }

    private static void showMethod(Activity page, TextView row, String[] labels, boolean ar) {
        row.setText((ar ? "طريقة حساب المواقيت · " : "Prayer time method · ") + labels[methodIndex(page)]);
    }

    private static void showOffsets(Activity page, TextView row, boolean ar) {
        int[] offsets = Lamma.offsets(page);
        StringBuilder text = new StringBuilder(ar ? "تعديل المواقيت بالدقائق · " : "Minutes to add · ");
        boolean any = false;
        for (int i = 0; i < 5; i++) {
            if (offsets[i] == 0) continue;
            if (any) text.append(ar ? "، " : ", ");
            text.append(Lamma.prayerName(page, FIVE[i])).append(' ').append(signed(offsets[i]));
            any = true;
        }
        if (!any) text.append(ar ? "بلا تعديل" : "none");
        row.setText(text);
    }

    private static void showHijri(Activity page, TextView row, boolean ar) {
        int shift = Lamma.hijriShift(page);
        String state = shift == 0 ? (ar ? "حسب تقويم أم القرى" : "as the Umm al-Qura calendar")
                : shift > 0 ? (ar ? "متقدّم يومًا (رمضان بدأ أبكر عندنا)" : "a day ahead (the month began earlier here)")
                : (ar ? "متأخر يومًا (رمضان بدأ بعدها بيوم عندنا)" : "a day behind (the month began later here)");
        row.setText((ar ? "اليوم الهجري · " : "Hijri day · ") + state);
    }
}
