package tv.lamma;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.widget.Toast;

import java.io.File;
import java.time.LocalDate;

import tv.lamma.core.PrayerTimes;

/**
 * The call to prayer, from a recording the owner put on the TV themselves (adhan.mp3, .ogg, .m4a or .wav in
 * the launcher's own files folder; `lamma.py adhan --file` copies it there). Lamma ships no recording.
 *
 * It sounds only while Home is on screen, at Dhuhr, Asr, Maghrib and Isha, once each; Fajr is left silent.
 * It stops when anything else is opened over Home, or when another app takes the sound. Without a file
 * nothing happens.
 */
final class LammaAdhan {

    private static final String PLAYED_KEY = "lamma_adhan_played";
    private static final String[] NAMES = {"adhan.mp3", "adhan.ogg", "adhan.m4a", "adhan.wav"};
    private static MediaPlayer player;

    private LammaAdhan() {
    }

    static File file(Context context) {
        File folder = context.getExternalFilesDir(null);
        if (folder == null) return null;
        for (String name : NAMES) {
            File file = new File(folder, name);
            if (file.isFile() && file.length() > 0) return file;
        }
        return null;
    }

    /** Called with Home's minute tick. Never throws: the home screen does not depend on this. */
    static void onTick(Activity home, LocalDate today, int minute) {
        try {
            File file = file(home);
            if (file == null) return;
            int[] times = Lamma.todayTimes(home);
            if (times == null) return;
            int[] prayers = {PrayerTimes.DHUHR, PrayerTimes.ASR, PrayerTimes.MAGHRIB, PrayerTimes.ISHA};
            for (int prayer : prayers) {
                // The tick is about once a minute, so the minute after counts too.
                if (minute != times[prayer] && minute != times[prayer] + 1) continue;
                String mark = today + "/" + prayer;
                SharedPreferences prefs = Lamma.prefs(home);
                if (mark.equals(prefs.getString(PLAYED_KEY, ""))) return;
                prefs.edit().putString(PLAYED_KEY, mark).apply();
                String name = Lamma.prayerName(home, prayer);
                Toast.makeText(home, Lamma.arabic(home) ? "حان الآن موعد أذان " + name : "It is time for " + name,
                        Toast.LENGTH_LONG).show();
                play(home.getApplicationContext(), file);
                stopWhenLeft(home);
                return;
            }
        } catch (RuntimeException e) {
            // A recording that cannot be played is the same as none.
        }
    }

    private static synchronized void play(Context context, File file) {
        stop();
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
        AudioFocusRequest request = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener(change -> {
                    if (change < 0) stop();
                })
                .build();
        if (audio == null || audio.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return;
        MediaPlayer mp = new MediaPlayer();
        try {
            mp.setAudioAttributes(attributes);
            mp.setDataSource(file.getAbsolutePath());
            mp.setOnCompletionListener(done -> {
                stop();
                audio.abandonAudioFocusRequest(request);
            });
            mp.prepare();
            mp.start();
            player = mp;
        } catch (java.io.IOException | RuntimeException e) {
            mp.release();
            audio.abandonAudioFocusRequest(request);
        }
    }

    /** The call is for people looking at Home: opening anything else ends it. */
    private static void stopWhenLeft(Activity home) {
        home.getApplication().registerActivityLifecycleCallbacks(new android.app.Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityPaused(Activity activity) {
                if (activity != home) return;
                stop();
                home.getApplication().unregisterActivityLifecycleCallbacks(this);
            }

            @Override public void onActivityCreated(Activity activity, android.os.Bundle state) { }
            @Override public void onActivityStarted(Activity activity) { }
            @Override public void onActivityResumed(Activity activity) { }
            @Override public void onActivityStopped(Activity activity) { }
            @Override public void onActivitySaveInstanceState(Activity activity, android.os.Bundle state) { }
            @Override public void onActivityDestroyed(Activity activity) { }
        });
    }

    private static synchronized void stop() {
        if (player == null) return;
        try {
            player.stop();
        } catch (RuntimeException ignored) {
            // already stopped
        }
        player.release();
        player = null;
    }
}
