package teavmfans.ts2jso.patch;

import module java.base;

/** What a library's patch decided, by declaration id. A rule that is never asked for is stale and stops the run. */
public final class Rules {
    final Map<String, Map<String, String>> byVerb = new TreeMap<>();
    final Set<String> used = new HashSet<>();

    public static final String NAME = "javaName", SKIP = "skip", TYPE = "type", INT = "asInt", KEEP = "keepTypeParams", TAG = "discriminant", NO_CONSTRUCTOR = "noConstructor", RUNTIME_NAME = "runtimeName", ABSENT = "absent-at-runtime", ACCEPT = "accept", WHOLE = "wholeNumbers", FRACTIONS = "fractions", EVENTS = "events", CALLBACKS = "sameCallbacksAs";

    /** Rules that belong to the binding of another package. They hold there and are checked there. */
    final Set<String> foreign = new HashSet<>();

    void put(String verb, String id, String value) { byVerb.computeIfAbsent(verb, _ -> new TreeMap<>()).put(id, value); }

    public void include(Rules other) {
        other.byVerb.forEach((verb, all) -> all.forEach((id, value) -> { put(verb, id, value); foreign.add(verb + " " + id); }));
        other.absent.forEach(id -> { absent.add(id); foreign.add(ABSENT + " " + id); });
    }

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
    /** Whether the numbers of a declaration are int: the library's rule, unless the type, the member or the overload is an exception. */
    public boolean whole(String... ids) {
        var rule = byVerb.getOrDefault(WHOLE, Map.of()).keySet().stream().filter(p -> ids[0].startsWith(p) && (!p.isEmpty() || ids[0].indexOf('#') < 0)).findFirst().orElse(null);
        if (rule == null) return false;
        get(WHOLE, rule);
        return Arrays.stream(ids).filter(id -> get(FRACTIONS, id) != null).count() == 0;
    }

    public String callbacksOf(String overload, String member) { return get(CALLBACKS, overload, member); }

    /** The type that lists the events of a class, and after it the methods that take them; empty when there is none. */
    public List<String> events(String id) { var v = get(EVENTS, id); return v == null ? List.of() : List.of(v.split(" ")); }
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
        return Stream.concat(absent.stream().map(id -> ABSENT + " " + id), byVerb.entrySet().stream().flatMap(v -> v.getValue().keySet().stream().map(id -> v.getKey() + " " + id))).filter(r -> !used.contains(r) && !foreign.contains(r)).toList();
    }

    public int size() { return (int) byVerb.entrySet().stream().flatMap(v -> v.getValue().keySet().stream().map(id -> v.getKey() + " " + id)).filter(r -> !foreign.contains(r)).count(); }
}
