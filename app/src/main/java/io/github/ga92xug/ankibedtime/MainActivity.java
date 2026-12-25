package io.github.ga92xug.ankibedtime;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    static final String CLAUDE = "com.anthropic.claude";
    private static final List<String> COUNTS = Arrays.asList("10", "15", "20", "30", "50");

    private final ExecutorService background = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private TextView wordsView;
    private EditText promptView;
    private Button send, copy, grant;
    private Spinner deck, field, count;
    private List<String> words = Collections.emptyList();
    /** Increased on every load so that a slow, outdated answer is dropped. */
    private int generation;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.main);
        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        wordsView = findViewById(R.id.words);
        promptView = findViewById(R.id.prompt);
        send = findViewById(R.id.send);
        copy = findViewById(R.id.copy);
        grant = findViewById(R.id.grant);
        deck = findViewById(R.id.deck);
        field = findViewById(R.id.field);
        count = findViewById(R.id.count);

        promptView.setText(prefs.getString("prompt", getString(R.string.default_prompt)));
        show(count, COUNTS, prefs.getString("count", "20"));
        remember(deck, "deck");
        remember(field, "field");
        remember(count, "count");

        send.setOnClickListener(v -> openClaude());
        copy.setOnClickListener(v -> copyMessage());
        grant.setOnClickListener(v -> askPermission());
        findViewById(R.id.reload).setOnClickListener(v -> load());

        if (state == null && installed() && !permitted()) askPermission();
    }

    @Override
    protected void onStart() {
        super.onStart();
        load();
    }

    @Override
    protected void onStop() {
        super.onStop();
        prefs.edit().putString("prompt", promptView.getText().toString()).apply();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        background.shutdown();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        load();
    }

    private boolean installed() {
        try {
            getPackageManager().getPackageInfo(AnkiReader.PACKAGE, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private boolean permitted() {
        return checkSelfPermission(AnkiReader.PERMISSION) == PackageManager.PERMISSION_GRANTED;
    }

    private void askPermission() {
        requestPermissions(new String[] {AnkiReader.PERMISSION}, 1);
    }

    private void load() {
        int current = ++generation;
        setWords(Collections.emptyList());
        grant.setVisibility(View.GONE);
        if (!installed()) {
            wordsView.setText(R.string.no_anki);
            return;
        }
        if (!permitted()) {
            wordsView.setText(R.string.need_permission);
            grant.setVisibility(View.VISIBLE);
            return;
        }
        wordsView.setText(R.string.loading);

        String savedDeck = prefs.getString("deck", "Spanisch 5000");
        String savedField = prefs.getString("field", "Spanisch");
        int limit = Integer.parseInt(prefs.getString("count", "20"));
        AnkiReader reader = new AnkiReader(getContentResolver());
        background.execute(() -> {
            try {
                List<String> decks = reader.decks();
                String chosen = decks.contains(savedDeck) || decks.isEmpty() ? savedDeck : decks.get(0);
                AnkiReader.Result result = reader.words(chosen, savedField, limit);
                runOnUiThread(() -> {
                    if (current != generation || isDestroyed()) return;
                    show(deck, decks, chosen);
                    show(field, new ArrayList<>(result.fields), result.field);
                    setWords(result.words);
                });
            } catch (RuntimeException e) {
                // Whatever AnkiDroid throws arrives here through the provider
                runOnUiThread(() -> {
                    if (current != generation || isDestroyed()) return;
                    wordsView.setText(getString(R.string.read_failed, e.getMessage()));
                });
            }
        });
    }

    private void setWords(List<String> newWords) {
        words = newWords;
        send.setEnabled(!words.isEmpty());
        copy.setEnabled(!words.isEmpty());
        if (words.isEmpty()) wordsView.setText(R.string.no_words);
        else wordsView.setText(String.join(" · ", words));
    }

    private String message() {
        return Words.buildMessage(promptView.getText().toString(), words);
    }

    private void openClaude() {
        Intent share = new Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, message());
        try {
            startActivity(new Intent(share).setPackage(CLAUDE));
        } catch (ActivityNotFoundException e) {
            startActivity(Intent.createChooser(share, null));
        }
    }

    private void copyMessage() {
        getSystemService(ClipboardManager.class)
                .setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), message()));
        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
    }

    private void show(Spinner spinner, List<String> items, String selected) {
        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, items);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setTag(selected);
        spinner.setAdapter(adapter);
        int position = items.indexOf(selected);
        if (position >= 0) spinner.setSelection(position);
    }

    /** Saves a choice and reloads, but only when it differs from what {@link #show} selected. */
    private void remember(Spinner spinner, String key) {
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String value = (String) parent.getItemAtPosition(position);
                if (value.equals(spinner.getTag())) return;
                spinner.setTag(value);
                prefs.edit().putString(key, value).apply();
                load();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }
}
