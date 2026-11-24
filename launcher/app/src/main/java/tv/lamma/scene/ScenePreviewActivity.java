package tv.lamma.scene;

import android.app.Activity;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.view.KeyEvent;

/**
 * Shows one country's backdrop at one time of day, full screen, for checking the drawings:
 *
 * <pre>adb shell am start -n PACKAGE/tv.lamma.scene.ScenePreviewActivity --es country KW --ei minute 1140</pre>
 *
 * Left and right step through the day an hour at a time; up and down through the countries.
 * Debug builds only; a release build closes it at once.
 */
public final class ScenePreviewActivity extends Activity {

    private static final String[] COUNTRIES = {"IQ", "AE", "OM", "SA", "JO", "LB", "SY", "BH", "QA", "KW", ""};
    private SceneView view;
    private int country;
    private int minute;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if ((getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) == 0) {
            finish();
            return;
        }
        String wanted = getIntent().getStringExtra("country");
        for (int i = 0; i < COUNTRIES.length; i++) if (COUNTRIES[i].equals(wanted)) country = i;
        minute = getIntent().getIntExtra("minute", 720);
        view = new SceneView(this);
        setContentView(view);
        view.preview(COUNTRIES[country], minute);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (view == null) return super.onKeyDown(keyCode, event);
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_RIGHT: minute = (minute + 60) % 1440; break;
            case KeyEvent.KEYCODE_DPAD_LEFT: minute = (minute + 1380) % 1440; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: country = (country + 1) % COUNTRIES.length; break;
            case KeyEvent.KEYCODE_DPAD_UP: country = (country + COUNTRIES.length - 1) % COUNTRIES.length; break;
            default: return super.onKeyDown(keyCode, event);
        }
        view.preview(COUNTRIES[country], minute);
        return true;
    }
}
