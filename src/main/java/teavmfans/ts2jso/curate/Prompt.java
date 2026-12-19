package teavmfans.ts2jso.curate;

import module java.base;
import teavmfans.ts2jso.binding.*;
import teavmfans.ts2jso.report.ReportLine;

/** The prompt file: goal and instructions, reference examples, success criteria. */
final class Prompt {
    private Prompt() {}

    static String text(Binding b, Task task, List<ReportLine> open, Score score) {
        var c = b.config();
        var values = new LinkedHashMap<String, String>();
        values.put("npm", c.npm() + " " + c.version());
        values.put("dir", b.dir().toString().replace('\\', '/'));
        values.put("count", String.valueOf(open.size()));
        values.put("items", open.stream().map(Prompt::item).collect(Collectors.joining("\n\n")));
        values.put("reference", Examples.resource("/teavmfans/ts2jso/patch-reference.md"));
        values.put("examples", task.reasons().stream().map(Examples::name).distinct().map(Examples::text).collect(Collectors.joining("\n\n")) + own(b));
        values.put("score", score.text());
        values.put("testsBefore", String.valueOf(task.testsBefore()));
        values.put("testsWanted", String.valueOf(task.testsWanted()));
        var text = Examples.resource("/teavmfans/ts2jso/curation-prompt.md");
        for (var e : values.entrySet()) text = text.replace("@" + e.getKey() + "@", e.getValue());
        return text;
    }

    static String item(ReportLine r) {
        return "### `" + r.id() + "`\n\n- Reason: " + String.join(", ", r.reasons()) + "\n- TypeScript: `" + (r.ts() == null ? "(see the declaration)" : r.ts()) + "`\n- Java now: "
                + (r.java().isEmpty() ? "nothing" : r.java().stream().map(j -> "`" + j + "`").collect(Collectors.joining(", ")));
    }

    /** The patch that exists already is the closest example there is. */
    static String own(Binding b) {
        try {
            var f = b.dir().resolve("patch/Patch.java");
            return Files.exists(f) ? "\n\n### The patch this library has so far (add to it)\n\n```java\n" + Files.readString(f).strip() + "\n```" : "";
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
