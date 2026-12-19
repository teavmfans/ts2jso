package teavmfans.ts2jso.patch;

import module java.base;

/** What a library's patch decided, by declaration id. A rule that is never asked for is stale and stops the run. */
public final class Rules {
    final Map<String, Map<String, String>> byVerb = new TreeMap<>();
    final Set<String> used = new HashSet<>();

    public static final String NAME = "javaName", SKIP = "skip", TYPE = "type", INT = "asInt", KEEP = "keepTypeParams", TAG = "discriminant", NO_CONSTRUCTOR = "noConstructor", RUNTIME_NAME = "runtimeName", ABSENT = "absent-at-runtime", ACCEPT = "accept";

    void put(String verb, String id, String value) { byVerb.computeIfAbsent(verb, _ -> new TreeMap<>()).put(id, value); }

    String get(String verb, String id) {
        var v = byVerb.getOrDefault(verb, Map.of()).get(id);
        if (v != null) used.add(verb + " " + id);
        return v;
    }

    /** The rule for one overload, or else for the member as a whole. */
    String get(String verb, String overload, String member) {
        var v = get(verb, overload);
        return v != null ? v : get(verb, member);
    }

    public String javaName(String overload, String member) { return get(NAME, overload, member); }

    /** Names the declarations have and the real runtime does not (patch/absent.txt, written by {@code ts2jso learn}). */
    final Set<String> absent = new TreeSet<>();

    public void absent(Collection<String> ids) { absent.addAll(ids); }

    boolean isAbsent(String id) {
        if (absent.contains(id)) used.add(ABSENT + " " + id);
        return absent.contains(id);
    }

    public String skipType(String id) { return get(SKIP, id); }
    public String skipScope(String id) { return isAbsent(id) ? ABSENT : null; }
    public String runtimeName(String id) { return get(RUNTIME_NAME, id); }
    public String runtimeName(String id, String declared) { return Objects.requireNonNullElse(get(RUNTIME_NAME, id), declared); }

    public String skip(String overload, String member) {
        var why = get(SKIP, overload, member);
        return why != null ? why : isAbsent(member) ? ABSENT : null;
    }

    public String type(String id) { return get(TYPE, id); }
    /** Why a weaker type than the original is fine here; null when nobody has said so. */
    public String accepted(String id) { return get(ACCEPT, id); }
    public boolean asInt(String id) { return get(INT, id) != null; }
    public boolean noConstructor(String id) { return get(NO_CONSTRUCTOR, id) != null || isAbsent(id); }
    public String tag(String id) { return get(TAG, id); }

    /** "Type<T>" for each type parameter to keep although it has a default. */
    public Set<String> kept() {
        var out = new TreeSet<String>();
        byVerb.getOrDefault(KEEP, Map.of()).forEach((id, names) -> { for (var n : names.split(",")) out.add(id + "<" + n + ">"); });
        return out;
    }

    public void markKept(String type) { get(KEEP, type); }

    public List<String> stale() {
        return Stream.concat(absent.stream().map(id -> ABSENT + " " + id), byVerb.entrySet().stream().flatMap(v -> v.getValue().keySet().stream().map(id -> v.getKey() + " " + id))).filter(r -> !used.contains(r)).toList();
    }

    public int size() { return byVerb.values().stream().mapToInt(Map::size).sum(); }
}
