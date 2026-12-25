package io.github.ga92xug.ankibedtime;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reads from AnkiDroid's content provider. Only ever queries, never writes.
 * Contract: https://github.com/ankidroid/Anki-Android/blob/main/api/src/main/java/com/ichi2/anki/FlashCardsContract.kt
 */
final class AnkiReader {
    static final String PACKAGE = "com.ichi2.anki";
    static final String PERMISSION = "com.ichi2.anki.permission.READ_WRITE_DATABASE";
    private static final Uri BASE = Uri.parse("content://com.ichi2.anki.flashcards");
    private static final String FIELD_SEPARATOR = "\u001f";

    static final class Result {
        final List<String> words = new ArrayList<>();
        /** Every field name seen, for the field picker. */
        final Set<String> fields = new LinkedHashSet<>();
        /** The field the words were taken from. */
        String field;
    }

    private static final class Note {
        long noteType;
        String[] values;
    }

    private final ContentResolver resolver;

    AnkiReader(ContentResolver resolver) {
        this.resolver = resolver;
    }

    List<String> decks() {
        List<String> names = new ArrayList<>();
        try (Cursor c = resolver.query(Uri.withAppendedPath(BASE, "decks"),
                new String[] {"deck_name"}, null, null, null)) {
            while (c != null && c.moveToNext()) names.add(c.getString(0));
        }
        return names;
    }

    /**
     * @param wantedField field to read; if no note type here has it, the first field is used
     */
    Result words(String deck, String wantedField, int limit) {
        List<Note> notes = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        for (String search : Words.searches(deck)) {
            if (notes.size() >= limit) break;
            List<Note> group = new ArrayList<>();
            try (Cursor c = resolver.query(Uri.withAppendedPath(BASE, "notes"),
                    new String[] {"_id", "mid", "flds"}, search, null, null)) {
                // AnkiDroid returns null when nothing matches
                while (c != null && c.moveToNext()) {
                    if (!seen.add(c.getLong(0))) continue;
                    Note note = new Note();
                    note.noteType = c.getLong(1);
                    note.values = c.getString(2).split(FIELD_SEPARATOR, -1);
                    group.add(note);
                }
            }
            // Otherwise a backlog would give the same words every night
            Collections.shuffle(group);
            notes.addAll(group);
        }

        Map<Long, List<String>> fieldsByType = new HashMap<>();
        Result result = new Result();
        for (Note note : notes) {
            if (!fieldsByType.containsKey(note.noteType)) {
                List<String> names = fieldNames(note.noteType);
                fieldsByType.put(note.noteType, names);
                result.fields.addAll(names);
            }
        }
        if (result.fields.contains(wantedField)) {
            result.field = wantedField;
        } else if (!result.fields.isEmpty()) {
            result.field = result.fields.iterator().next();
        }

        Set<String> words = new LinkedHashSet<>();
        for (Note note : notes) {
            if (words.size() >= limit) break;
            int index = Math.max(0, fieldsByType.get(note.noteType).indexOf(result.field));
            String word = index < note.values.length ? Words.clean(note.values[index]) : "";
            if (!word.isEmpty()) words.add(word);
        }
        result.words.addAll(words);
        return result;
    }

    private List<String> fieldNames(long noteType) {
        try (Cursor c = resolver.query(Uri.withAppendedPath(BASE, "models/" + noteType),
                new String[] {"field_names"}, null, null, null)) {
            if (c == null || !c.moveToFirst()) return Collections.emptyList();
            return Arrays.asList(c.getString(0).split(FIELD_SEPARATOR, -1));
        }
    }
}
