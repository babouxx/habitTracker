package com.baboux.perso.habittracker.task;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Sépare les {@code #tags} d'un titre saisi, à la création d'une tâche seulement. */
public final class TaskTitleParser {

    public record ParsedTitle(String title, List<String> tags) {
    }

    /** Un tag commence un mot et se termine avec lui : {@code C#} ou {@code #1!} n'en sont pas. */
    private static final Pattern TAG = Pattern.compile("(?<=^|\\s)#([\\p{L}\\p{N}_-]{1,100})(?=\\s|$)");

    private TaskTitleParser() {
    }

    public static ParsedTitle parse(String raw) {
        Matcher matcher = TAG.matcher(raw);
        List<String> tags = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        List<String> pieces = new ArrayList<>();
        int last = 0;
        while (matcher.find()) {
            String tag = matcher.group(1);
            if (seen.add(tag.toLowerCase(Locale.ROOT))) {
                tags.add(tag);
            }
            addPiece(pieces, raw.substring(last, matcher.start()));
            last = matcher.end();
        }
        if (tags.isEmpty()) {
            return new ParsedTitle(raw.strip(), List.of());
        }
        addPiece(pieces, raw.substring(last));
        return new ParsedTitle(String.join(" ", pieces), List.copyOf(tags));
    }

    private static void addPiece(List<String> pieces, String text) {
        String piece = text.strip();
        if (!piece.isEmpty()) {
            pieces.add(piece);
        }
    }
}
