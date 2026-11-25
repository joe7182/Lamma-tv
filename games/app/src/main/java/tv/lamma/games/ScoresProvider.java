package tv.lamma.games;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

import java.time.LocalDate;
import java.util.List;

import tv.lamma.core.Scoreboard;

/**
 * Read-only: who makes the tea this week, for the Lamma home screen's card. One row, one column ("tea"),
 * empty when nobody has played. Nothing can be written through it.
 */
public final class ScoresProvider extends ContentProvider {

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        MatrixCursor cursor = new MatrixCursor(new String[]{"tea"});
        if (getContext() == null) return cursor;
        List<Scoreboard.Row> week = Scoreboard.week(
                Games.prefs(getContext()).getString(Games.SCORES_KEY, ""), LocalDate.now().toEpochDay());
        String tea = Scoreboard.teaMaker(week);
        if (tea != null) cursor.addRow(new Object[]{tea});
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        return "vnd.android.cursor.item/vnd.tv.lamma.games.tea";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] args) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] args) {
        return 0;
    }
}
