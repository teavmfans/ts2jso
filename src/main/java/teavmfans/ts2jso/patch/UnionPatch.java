package teavmfans.ts2jso.patch;

/** Decisions about one union type. */
public final class UnionPatch {
    final Rules rules;
    final String id;

    UnionPatch(Rules rules, String id) {
        this.rules = rules;
        this.id = id;
    }

    /** The property whose value tells the members apart, when the generator does not find it or picks another. */
    public UnionPatch discriminant(String property) {
        rules.put(Rules.TAG, id, property);
        return this;
    }
}
