package io.github.ga92xug.ankibedtime;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ComponentName;
import android.content.pm.PackageInfo;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class AppTest {

    /** Answers like AnkiDroid's CardContentProvider, including null for "nothing found". */
    public static class FakeAnki extends ContentProvider {
        static boolean empty, broken;

        @Override
        public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
            if (broken) throw new IllegalStateException("storage is not configured");
            MatrixCursor c = new MatrixCursor(projection);
            switch (uri.getPathSegments().get(0)) {
                case "decks":
                    c.addRow(new Object[] {"Default"});
                    c.addRow(new Object[] {"Spanisch 5000"});
                    return c;
                case "models":
                    c.addRow(new Object[] {"Deutsch\u001fSpanisch"});
                    return c;
                case "notes":
                    if (empty) return null;
                    if (selection.endsWith("rated:1:1")) {
                        c.addRow(new Object[] {1L, 9L, "Eule\u001f<b>la lechuza</b>[sound:a.mp3]"});
                    } else if (selection.endsWith("is:due")) {
                        c.addRow(new Object[] {1L, 9L, "Eule\u001fla lechuza"});
                        c.addRow(new Object[] {2L, 9L, "Traum\u001fel&nbsp;sue&ntilde;o<br>so&ntilde;ar"});
                    } else {
                        return null;
                    }
                    return c;
                default:
                    throw new IllegalArgumentException(uri.toString());
            }
        }

        @Override public boolean onCreate() { return true; }
        @Override public String getType(Uri uri) { return null; }
        @Override public Uri insert(Uri u, ContentValues v) { throw new AssertionError("must not write"); }
        @Override public int delete(Uri u, String s, String[] a) { throw new AssertionError("must not write"); }
        @Override public int update(Uri u, ContentValues v, String s, String[] a) { throw new AssertionError("must not write"); }
    }

    private MainActivity start(boolean empty, boolean broken, boolean permitted) throws Exception {
        FakeAnki.empty = empty;
        FakeAnki.broken = broken;
        PackageInfo anki = new PackageInfo();
        anki.packageName = AnkiReader.PACKAGE;
        shadowOf(RuntimeEnvironment.getApplication().getPackageManager()).installPackage(anki);
        Robolectric.setupContentProvider(FakeAnki.class, "com.ichi2.anki.flashcards");
        if (permitted) shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(AnkiReader.PERMISSION);
        MainActivity activity = Robolectric.setupActivity(MainActivity.class);
        for (int i = 0; i < 40; i++) {
            shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(25);
        }
        return activity;
    }

    private String shown(MainActivity a) {
        return ((TextView) a.findViewById(R.id.words)).getText().toString();
    }

    @Test
    public void forgottenWordsComeFirstWithoutHtmlOrDuplicates() throws Exception {
        assertEquals("la lechuza · el sueño soñar", shown(start(false, false, true)));
    }

    @Test
    public void sendsTheMessageToClaude() throws Exception {
        MainActivity a = start(false, false, true);
        ComponentName claude = new ComponentName(MainActivity.CLAUDE, "Main");
        IntentFilter filter = new IntentFilter(Intent.ACTION_SEND, "text/plain");
        filter.addCategory(Intent.CATEGORY_DEFAULT);
        shadowOf(a.getPackageManager()).addActivityIfNotPresent(claude);
        shadowOf(a.getPackageManager()).addIntentFilterForActivity(claude, filter);
        a.findViewById(R.id.send).performClick();
        Intent sent = shadowOf(a).getNextStartedActivity();
        assertEquals(MainActivity.CLAUDE, sent.getPackage());
        String text = sent.getStringExtra(Intent.EXTRA_TEXT);
        assertTrue(text, text.contains("\n\nla lechuza\nel sueño soñar\n\n"));
        assertTrue(text, text.endsWith("Theme (if empty, surprise me): "));
    }

    @Test
    public void emptyPromptSendsOnlyTheWords() {
        assertEquals("a\nb", Words.buildMessage(" ", Arrays.asList("a", "b")));
        assertEquals("Hi\n\na", Words.buildMessage("Hi", Arrays.asList("a")));
    }

    @Test
    public void explainsWhenThereIsNothingOrAnkiFails() throws Exception {
        MainActivity a = start(true, false, true);
        assertTrue(shown(a).startsWith("Nothing forgotten"));
        assertFalse(a.findViewById(R.id.send).isEnabled());
        assertTrue(shown(start(false, true, true)).contains("storage is not configured"));
    }

    @Test
    public void asksForPermission() throws Exception {
        MainActivity a = start(false, false, false);
        assertEquals(View.VISIBLE, a.findViewById(R.id.grant).getVisibility());
        assertFalse(a.findViewById(R.id.send).isEnabled());
    }

    @Test
    public void escapesDeckNames() {
        assertEquals("a\\_b\\*\\\"c\\\\", Words.escape("a_b*\"c\\"));
    }
}
