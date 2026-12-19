package teavmfans.ts2jso.curate;

import module java.base;

/** The worked cases shipped with ts2jso, one file per reason code: the TypeScript, the problem, the patch, the Java that results. */
public final class Examples {
    private Examples() {}

    static final String FOLDER = "/teavmfans/ts2jso/examples/";
    public static final List<String> ALL = List.of("overload-merged", "renamed", "unresolved", "conditional-type", "mapped-type", "indexed-access", "union-no-test", "wrong-number");

    /** The case for a reason, such as "unresolved:Foo"; the general one when the reason has none of its own. */
    public static String name(String reason) {
        var base = reason.replaceFirst(":.*", "");
        return ALL.contains(base) ? base : "conditional-type";
    }

    public static String text(String name) { return resource(FOLDER + name + ".md"); }

    static String resource(String path) {
        try (var in = Examples.class.getResourceAsStream(path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
