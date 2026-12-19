package teavmfans.ts2jso.lower;

import module java.base;
import teavmfans.ts2jso.ast.*;

/** Replaces type variables. After qualification a variable T is written as a reference named "%T". */
public final class Subst {
    private Subst() {}

    public static boolean isVar(TsType t) { return t instanceof TRef r && r.name().startsWith("%"); }
    public static TRef var(String name) { return new TRef("%" + name, List.of()); }

    public static TsType apply(TsType t, Map<String, TsType> with) {
        if (t == null || with.isEmpty()) return t;
        return switch (t) {
            case TRef r when r.name().startsWith("%") && with.containsKey(r.name().substring(1)) -> with.get(r.name().substring(1));
            case TFunction f when f.typeParams().stream().anyMatch(p -> with.containsKey(p.name())) -> {
                var inner = new HashMap<>(with);
                f.typeParams().forEach(p -> inner.remove(p.name()));
                yield inner.isEmpty() ? f : AstMap.children(f, x -> apply(x, inner));
            }
            default -> AstMap.children(t, x -> apply(x, with));
        };
    }

    public static TsMember apply(TsMember m, Map<String, TsType> with) {
        return with.isEmpty() ? m : AstMap.member(m, t -> apply(t, with));
    }

    public static Set<String> free(TsType t) {
        var out = new LinkedHashSet<String>();
        free(t, out);
        return out;
    }

    static void free(TsType t, Set<String> out) {
        if (t == null) return;
        if (t instanceof TRef r && r.name().startsWith("%")) { out.add(r.name().substring(1)); return; }
        var found = new LinkedHashSet<String>();
        AstMap.children(t, x -> { free(x, found); return x; });
        if (t instanceof TFunction f) f.typeParams().forEach(p -> found.remove(p.name()));
        out.addAll(found);
    }
}
