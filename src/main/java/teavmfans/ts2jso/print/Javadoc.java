package teavmfans.ts2jso.print;

import module java.base;

/** A TypeScript doc comment as Javadoc that javac and the javadoc tool accept. */
final class Javadoc {
    private Javadoc() {}

    static final Pattern
        LINK = Pattern.compile("\\[([^\\]]+)]\\((https?://[^)\\s]+)\\)"),
        TAG = Pattern.compile("^@(?!deprecated|see|since)\\w+.*");

    static String of(String raw, String extra, String indent) {
        var lines = raw == null ? new ArrayList<String>() : new ArrayList<>(clean(raw));
        if (extra != null) lines.add(escape(extra));
        while (!lines.isEmpty() && lines.getFirst().isBlank()) lines.removeFirst();
        while (!lines.isEmpty() && lines.getLast().isBlank()) lines.removeLast();
        if (lines.isEmpty()) return "";
        if (lines.size() == 1) return indent + "/** " + lines.getFirst() + " */\n";
        return lines.stream().map(l -> (indent + " * " + l).stripTrailing() + "\n").collect(Collectors.joining("", indent + "/**\n", indent + " */\n"));
    }

    static List<String> clean(String raw) {
        var body = raw.replaceFirst("^/\\*\\*", "").replaceFirst("\\*/$", "");
        return body.lines().map(l -> l.strip().replaceFirst("^\\*\\s?", "")).filter(l -> !TAG.matcher(l).matches()).map(Javadoc::escape).toList();
    }

    static String escape(String l) {
        var s = l.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\\", "&#92;").replace("*/", "*&#47;").replace("{", "&#123;").replace("}", "&#125;");
        s = s.startsWith("@") ? s : s.replace("@", "&#64;");
        s = LINK.matcher(s).replaceAll("<a href=\"$2\">$1</a>");
        return s.replaceAll("\\*\\*`?([^*`]+)`?\\*\\*", "<b>$1</b>").replaceAll("`([^`]+)`", "<code>$1</code>");
    }
}
