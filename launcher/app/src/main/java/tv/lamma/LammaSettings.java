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
}
