package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.parse.DtsParser;
import teavmfans.ts2jso.patch.*;
import teavmfans.ts2jso.print.JavaPrinter;
import teavmfans.ts2jso.report.*;
import teavmfans.ts2jso.scope.*;

import static org.junit.jupiter.api.Assertions.*;

/** Generates from a few lines of TypeScript, for tests. */
public final class Gen {
    public final Map<String, String> java = new TreeMap<>();
    public final Report report;
    public final Rules rules;

    public Gen(String typescript, LibraryPatch patch) { this(typescript, patched(patch)); }

    static Patcher patched(LibraryPatch patch) {
        var p = new Patcher(new Ids(List.of(Library.of("t", List.of()))));
        patch.apply(p);
        return p;
    }

    public Gen(String typescript, Patcher patcher) {
        var parsed = DtsParser.parse("test.d.ts", typescript);
        assertTrue(parsed.diagnostics().isEmpty(), () -> "does not parse: " + parsed.diagnostics());
        rules = patcher.rules();
        var g = new Generator("t", patcher.parsed(parsed.decls()), rules);
        var decls = g.run();
        patcher.modelled(decls);
        decls.forEach(d -> java.put(d.fullName().substring(2), JavaPrinter.print(d)));
        report = g.report();
    }

    /** Packages by name and text, what others import first; the last one is the one the run is for, and its Java package is t. */
    Gen(LibraryPatch patch, String... npmAndText) { this(patch, libraries(npmAndText)); }

    static List<Library> libraries(String... npmAndText) {
        var libraries = new ArrayList<Library>();
        for (var i = 0; i < npmAndText.length; i += 2) {
            var parsed = DtsParser.parse(npmAndText[i] + ".d.ts", npmAndText[i + 1]);
            assertTrue(parsed.diagnostics().isEmpty(), () -> "does not parse: " + parsed.diagnostics());
            var last = i == npmAndText.length - 2;
            libraries.add(new Library(npmAndText[i], last ? "t" : npmAndText[i].replace('-', '_'), npmAndText[i], last, parsed.decls()));
        }
        return libraries;
    }

    /** The last library is the one the run is for, and its Java package is t. */
    Gen(LibraryPatch patch, List<Library> libraries) {
        var patcher = new Patcher(new Ids(List.of(libraries.getLast())));
        patch.apply(patcher);
        rules = patcher.rules();
        var g = new Generator(libraries, rules);
        g.run().forEach(d -> java.put(d.fullName().substring(2), JavaPrinter.print(d)));
        libraries.subList(0, libraries.size() - 1).forEach(l -> g.decls(l).forEach(d -> java.put(d.fullName(), JavaPrinter.print(d))));
        report = g.report();
    }

    public static Gen packages(String... npmAndText) { return new Gen(_ -> {}, npmAndText); }

    static Gen of(String typescript) { return new Gen(typescript, _ -> {}); }

    void has(String type, String... lines) {
        var text = java.get(type);
        assertNotNull(text, () -> "no " + type + " in " + java.keySet());
        for (var l : lines) assertTrue(text.contains(l), () -> "missing: " + l + "\nin:\n" + text);
    }

    void hasNot(String type, String... lines) { for (var l : lines) assertFalse(java.get(type).contains(l), () -> "should not be there: " + l + "\nin:\n" + java.get(type)); }

    ReportLine line(String id) { return report.lines().stream().filter(l -> l.id().equals(id)).findFirst().orElseThrow(() -> new AssertionError("no report line " + id)); }
}
