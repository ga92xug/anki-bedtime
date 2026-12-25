package io.github.ga92xug.ankibedtime;

import android.text.Html;

import java.util.List;

/** Text handling that needs no access to AnkiDroid. */
final class Words {
    static final String PLACEHOLDER = "{words}";

    /** Skips the tutorial cards of the "Spanisch 5000" deck. */
    private static final String NOT_WANTED = " -is:suspended -\"Seite 3 aufrufen\"";

    private Words() {}

    /** Anki searches, most useful for tonight first. */
    static String[] searches(String deck) {
        String inDeck = "\"deck:" + escape(deck) + "\"" + NOT_WANTED;
        return new String[] {
            inDeck + " rated:1:1",  // answered "Again" today
            inDeck + " is:due",     // still waiting
            inDeck + " prop:due=1", // coming up tomorrow
        };
    }

    /** Escapes the characters that are special inside a quoted Anki search. */
    static String escape(String s) {
        return s.replaceAll("([\\\\\"*_])", "\\\\$1");
    }

    /** Turns the HTML of a card field into one line of plain text. */
    static String clean(String html) {
        String s = html.replaceAll("\\[(sound|anki):[^\\]]*\\]", " ");
        s = Html.fromHtml(s, Html.FROM_HTML_MODE_LEGACY).toString();
        return s.replace("\uFFFC", " ").replaceAll("[\\s\\u00A0]+", " ").trim();
    }

    static String buildMessage(String template, List<String> words) {
        String list = String.join("\n", words);
        if (template.trim().isEmpty()) return list;
        if (!template.contains(PLACEHOLDER)) return template + "\n\n" + list;
        return template.replace(PLACEHOLDER, list);
    }
}
