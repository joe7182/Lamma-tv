package tv.lamma;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import tv.lamma.core.Cities;

/**
 * Lets the installer set Lamma up over adb, so the family does not have to walk through settings with the
 * remote, and read back what this TV got:
 *
 * <pre>
 * adb shell am broadcast -a tv.lamma.CONFIG -n PACKAGE/tv.lamma.LammaConfig \
 *     --es country IQ --es city basra --es backdrop auto
 * </pre>
 *
 * Every extra is optional; with none it only reports. The manifest guards it with WRITE_SECURE_SETTINGS,
 * which the adb shell holds and ordinary apps cannot, so nothing else on the TV can call it. The reply
 * (the broadcast's result data) is one line of key=value pairs.
 */
public final class LammaConfig extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        SharedPreferences.Editor edit = Lamma.prefs(context).edit();
        String country = intent.getStringExtra("country");
        if (country != null && Lamma.zone(country) != null) {
            edit.putString(Lamma.COUNTRY_KEY, country);
            Cities.City city = Cities.find(country, String.valueOf(intent.getStringExtra("city")));
            if (city != null) edit.putString(Lamma.CITY_KEY, city.id);
        }
        String backdrop = intent.getStringExtra("backdrop");
        if ("auto".equals(backdrop) || "live".equals(backdrop) || "still".equals(backdrop)) {
            edit.putString(Lamma.BACKDROP_KEY, backdrop);
        }
        String method = intent.getStringExtra("method");
        if (method != null) {
            boolean known = "auto".equals(method);
            for (tv.lamma.core.PrayerTimes.Method m : tv.lamma.core.PrayerTimes.Method.values()) {
                known |= m.name().equals(method);
            }
            if (known) edit.putString(Lamma.METHOD_KEY, method);
        }
        String offsets = intent.getStringExtra("offsets");
        if (offsets != null && offsets.matches("-?\\d{1,2}(,-?\\d{1,2}){4}")) edit.putString(Lamma.OFFSETS_KEY, offsets);
        String hijri = intent.getStringExtra("hijri");
        if ("-1".equals(hijri) || "0".equals(hijri) || "1".equals(hijri)) {
            edit.putInt(Lamma.HIJRI_KEY, Integer.parseInt(hijri));
        }
        edit.commit();
        Cities.City city = Lamma.city(context);
        setResultData("country=" + Lamma.country(context)
                + " city=" + (city == null ? "" : city.id)
                + " backdrop=" + Lamma.backdropChoice(context)
                + " backdrop_now=" + (Lamma.liveBackdrop(context) ? "live" : "still")
                + " auto_would_be=" + (Lamma.autoBackdropIsLive(context) ? "live" : "still")
                + " method=" + (city == null ? "" : Lamma.method(context, city.country).name())
                + " offsets=" + java.util.Arrays.toString(Lamma.offsets(context)).replace(" ", "")
                + " hijri=" + Lamma.hijriShift(context)
                + " adhan=" + (LammaAdhan.file(context) != null ? "file" : "none")
                + " today=" + java.util.Arrays.toString(Lamma.todayTimes(context)).replace(" ", ""));
    }
}
