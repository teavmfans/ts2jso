package teavmfans.ts2jso.patch;

/** Decisions about one property, method, function or constructor. */
public final class MemberPatch {
    final Rules rules;
    final String id;

    MemberPatch(Rules rules, String id) {
        this.rules = rules;
        this.id = id;
    }

    public MemberPatch javaName(String name) { return put(Rules.NAME, name); }
    public MemberPatch skip(String why) { return put(Rules.SKIP, why); }

    /** A number that is always whole: int instead of double. */
    public MemberPatch asInt() { return put(Rules.INT, "true"); }

    /** Another type than the declared one, written in TypeScript; for a method the whole signature: {@code (task: () => void) => void}. */
    public MemberPatch type(String typescript) { return put(Rules.TYPE, typescript); }

    /** The member's real name in JavaScript, when the declarations have it wrong. */
    public MemberPatch runtimeName(String name) { return put(Rules.RUNTIME_NAME, name); }

    /** Its callbacks are the types the method {@code other} of the same class has, so that {@code unobserve} takes the listener {@code observe} took. */
    public MemberPatch sameCallbacksAs(String other) { return put(Rules.CALLBACKS, other); }

    /** Its numbers can have fractions, in a library whose numbers are otherwise whole. */
    public MemberPatch fractions() { return put(Rules.FRACTIONS, "true"); }
    /** The report's remark on this declaration was looked at, and what was generated is fine as it is. */
    public MemberPatch accept(String why) { return put(Rules.ACCEPT, why); }

    MemberPatch put(String verb, String value) {
        rules.put(verb, id, value);
        return this;
    }
}
