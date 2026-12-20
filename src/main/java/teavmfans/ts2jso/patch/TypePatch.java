package teavmfans.ts2jso.patch;

/** Decisions about one type. */
public final class TypePatch {
    final Rules rules;
    final String id;

    TypePatch(Rules rules, String id) {
        this.rules = rules;
        this.id = id;
    }

    public TypePatch javaName(String name) { return put(Rules.NAME, name); }
    public TypePatch skip(String why) { return put(Rules.SKIP, why); }

    /** Type parameters to keep although TypeScript gives them a default. */
    public TypePatch keepTypeParams(String... names) { return put(Rules.KEEP, String.join(",", names)); }

    /** The declarations call it a class, but no such name exists at run time: it can be neither made nor tested with instanceof. */
    public TypePatch noConstructor() { return put(Rules.NO_CONSTRUCTOR, "true"); }

    /** Where the class really is when that is not its own name: {@code crypto.DigestStream}. */
    public TypePatch runtimeName(String path) { return put(Rules.RUNTIME_NAME, path); }

    /**
     * Typed methods for events that are told apart by a string: {@code events("DocEvents", "on", "off")} gives {@code onUpdate(listener)} and
     * {@code offUpdate(listener)} for {@code on("update", listener)}, for every name in the type {@code DocEvents}.
     */
    public TypePatch events(String list, String... methods) { return put(Rules.EVENTS, list + " " + String.join(" ", methods)); }

    /** Its numbers can have fractions, in a library whose numbers are otherwise whole. */
    public TypePatch fractions() { return put(Rules.FRACTIONS, "true"); }
    /** The report's remark on this declaration was looked at, and what was generated is fine as it is. */
    public TypePatch accept(String why) { return put(Rules.ACCEPT, why); }

    TypePatch put(String verb, String value) {
        rules.put(verb, id, value);
        return this;
    }
}
