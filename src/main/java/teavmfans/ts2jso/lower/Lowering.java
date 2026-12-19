package teavmfans.ts2jso.lower;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.scope.*;

/** The questions the Java side asks about TypeScript types: the kind of a name, the head form of a type, its union members, its object members. */
public final class Lowering {
    final Program program;
    final Kinds kinds = new Kinds(this);
    final Heads heads = new Heads(this);
    final ObjectTypes objects = new ObjectTypes(this);
    final Set<String> keepParams;
    Set<String> notes = new LinkedHashSet<>();

    public Lowering(Program program, Set<String> keepParams) {
        this.program = program;
        this.keepParams = keepParams;
    }

    public Program program() { return program; }
    public Symbol symbol(TsType t) { return t instanceof TRef r ? program.symbol(r.name()) : null; }
    public Kind kind(Symbol s) { return kinds.of(s); }
    public Kind kind(TsType t) { var s = symbol(t); return s == null ? null : kind(s); }
    public TsType head(TsType t) { return heads.of(t); }
    public List<TsMember> members(TsType t) { return objects.all(t); }

    public void note(String reason) { notes.add(reason); }

    /** Runs an action and returns the reasons it noted for giving a weaker type than the original. */
    public Set<String> collecting(Runnable action) {
        var outer = notes;
        var mine = notes = new LinkedHashSet<>();
        try { action.run(); } finally { notes = outer; }
        return mine;
    }

    public List<TypeParam> params(Symbol s) {
        return s.decls().stream().map(Lowering::declared).filter(ps -> !ps.isEmpty()).findFirst().orElse(List.of());
    }

    static List<TypeParam> declared(TsDecl d) {
        return switch (d) {
            case DInterface i -> i.typeParams();
            case DClass k -> k.typeParams();
            case DTypeAlias a -> a.typeParams();
            default -> List.of();
        };
    }

    /** Java has no defaults for type parameters, so a parameter with one is replaced by it, as is one that stands for a string. */
    public boolean keeps(String owner, TypeParam p) {
        if (keepParams.contains(owner + "<" + p.name() + ">")) return true;
        return p.defaultType() == null && (p.constraint() == null || !Ts.isPrimitive(head(p.constraint())));
    }

    public List<TypeParam> kept(Symbol s) { return params(s).stream().filter(p -> keeps(s.id(), p)).toList(); }

    public Map<String, TsType> replaced(String owner, List<TypeParam> ps) {
        var out = new LinkedHashMap<String, TsType>();
        for (var p : ps) if (!keeps(owner, p)) out.put(p.name(), Subst.apply(p.defaultType() != null ? p.defaultType() : head(p.constraint()), out));
        return out;
    }

    /** Type arguments by parameter name, missing ones filled from the defaults. */
    public Map<String, TsType> bind(Symbol s, List<TsType> args) {
        var out = new LinkedHashMap<String, TsType>();
        var ps = params(s);
        for (var i = 0; i < ps.size(); i++) {
            var p = ps.get(i);
            out.put(p.name(), i < args.size() ? args.get(i) : p.defaultType() != null ? Subst.apply(p.defaultType(), out) : Ts.ANY);
        }
        return out;
    }

    public Norm norm(TsType t) {
        var flat = new LinkedHashMap<String, TsType>();
        var flags = new boolean[2];
        var alias = alias(t);
        flatten(t, flat, flags);
        if (flat.values().stream().anyMatch(Ts::isTop)) return new Norm(List.of(Ts.ANY), flags[0], flags[1], null);
        if (flat.containsKey("true") && flat.containsKey("false")) { flat.keySet().removeAll(List.of("true", "false")); flat.put("boolean", Ts.BOOLEAN); }
        return new Norm(List.copyOf(flat.values()), flags[0], flags[1], alias);
    }

    void flatten(TsType t, Map<String, TsType> out, boolean[] flags) {
        var h = head(t);
        if (h instanceof TUnion u) u.types().forEach(x -> flatten(x, out, flags));
        else if (h instanceof TRef r && (kind(r) == Kind.UNION || kind(r) == Kind.LITERALS)) flatten(kinds.body(symbol(r), r.args()), out, flags);
        else if (Ts.is(h, "null")) flags[0] = true;
        else if (Ts.is(h, "undefined", "void")) flags[1] = true;
        else if (!Ts.is(h, "never")) out.putIfAbsent(Ts.text(h), h);
    }

    String alias(TsType t) {
        var h = head(t);
        if (h instanceof TUnion u) {
            var real = u.types().stream().filter(x -> !Ts.is(head(x), "null", "undefined", "void")).toList();
            return real.size() == 1 ? alias(real.getFirst()) : null;
        }
        return h instanceof TRef r && (kind(r) == Kind.UNION || kind(r) == Kind.LITERALS) ? r.name() : null;
    }
}
