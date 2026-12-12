package com.team.puzzle;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Κανονικοποίηση απαντήσεων κειμένου: πεζά, χωρίς τόνους, ενιαία κενά. */
public final class AnswerNormalizer {

    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private AnswerNormalizer() {}

    public static String normalize(String input) {
        if (input == null) {
            return "";
        }
        String s = input.strip().toLowerCase(Locale.ROOT);
        s = Normalizer.normalize(s, Normalizer.Form.NFD);
        s = COMBINING_MARKS.matcher(s).replaceAll("");
        s = s.replace('ς', 'σ');
        return WHITESPACE.matcher(s).replaceAll(" ");
    }
}
