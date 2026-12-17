package zone.ancap.mechamises.domain.answering;

import java.util.regex.Pattern;

/** Only the author's own text contributes to the language decision. */
public enum Language {
    GERMAN,
    ENGLISH;

    private static final Pattern DE = words(
            "wer|wann|wo|wie|warum|weshalb|wieso|welche|ist|sind|kann|der|das|ein|eine|und|oder|für|gibt|nicht|bitte|erkläre|stimmt|erklären|bedeutet|auf|geld|steuern|über");
    private static final Pattern EN = words(
            "who|when|where|how|why|which|is|are|can|the|this|an|and|or|for|there|not|please|explain|true|what|does|mean|about|money|taxes");
    private static final Pattern TAG = Pattern.compile("@[a-zA-Z0-9_]+|https?://\\S+");

    private static Pattern words(String words) {
        return Pattern.compile("(?iU)\\b(?:" + words + ")\\b");
    }

    public static Language detect(String text, String hint) {
        String input = TAG.matcher(text).replaceAll(" ");
        long german = DE.matcher(input).results().count();
        long english = EN.matcher(input).results().count();
        if (german == 0 && english == 0) return "de".equals(hint) ? GERMAN : ENGLISH;
        return german > english ? GERMAN : ENGLISH;
    }
}
