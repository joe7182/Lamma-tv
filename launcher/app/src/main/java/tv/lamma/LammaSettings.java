package tv.lamma;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.widget.TextView;

import com.gathin.tvhome.R;

import java.util.List;

import tv.lamma.core.Cities;
import tv.lamma.games.GamesActivity;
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

    public static void attach(Activity page) {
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
        iftarRow.setOnClickListener(v -> page.startActivity(new Intent(page, IftarActivity.class)
                .putExtra(IftarActivity.EXTRA_PREVIEW_SECONDS, PREVIEW_SECONDS)));
        dominoRow.setOnClickListener(v -> page.startActivity(new Intent(page, GamesActivity.class)));
    }
}
