package teavmfans.ts2jso.lower;

import module java.base;

/** TypeScript's own standard types and the Java types that stand for them: a table in resources, {@code ts name | java class | arity | flags}. */
public final class LibTypes {
    /** @param nearest the Java class lacks some of the members */
    public record Lib(String ts, String java, int arity, boolean isClass, String test, boolean nearest) {}

    static final Map<String, Lib> TABLE = load();

    private LibTypes() {}

    static Map<String, Lib> load() {
        try (var in = LibTypes.class.getResourceAsStream("/teavmfans/ts2jso/lib-types.txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.isBlank() && !l.startsWith("#"))
                    .map(l -> l.trim().split("\\s+")).map(f -> new Lib(f[0], f[1].replace("~", ""), Integer.parseInt(f[2]), f[3].equals("class"), f.length > 4 ? f[4] : null, f[1].endsWith("~")))
                    .collect(Collectors.toMap(Lib::ts, l -> l, (a, _) -> a, LinkedHashMap::new));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static Lib get(String name) { return TABLE.get(name); }
    public static boolean isClass(String name) { return TABLE.containsKey(name) && TABLE.get(name).isClass(); }
    public static boolean isObject(String name) { return TABLE.containsKey(name); }
}
