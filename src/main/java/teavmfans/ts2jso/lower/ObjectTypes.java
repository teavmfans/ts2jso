package teavmfans.ts2jso.lower;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.scope.*;

/** Object types: their members, and the utility types that make one object type from another. */
final class ObjectTypes {
    final Lowering x;

    ObjectTypes(Lowering x) { this.x = x; }

    boolean isObject(TsType t) {
        return t instanceof TObject || t instanceof TIntersection || x.kind(t) == Kind.INTERFACE || x.kind(t) == Kind.CLASS
                || t instanceof TRef r && x.symbol(t) == null && LibTypes.isObject(r.name());
    }

    /** An object type that is only {@code [key: string]: T} is Record<string, T>. */
    static TsType plainRecord(TsType t) {
        return t instanceof TObject o && o.members().size() == 1 && o.members().getFirst() instanceof MIndex i && Ts.isString(i.params().getFirst().type()) ? Ts.ref("Record", Ts.STRING, i.type()) : t;
    }

    /** Every member, inherited ones included, the closest declaration first. */
    List<TsMember> all(TsType t) {
        var out = new ArrayList<TsMember>();
        all(x.head(t), out, new HashSet<>());
        return out;
    }

    void all(TsType t, List<TsMember> out, Set<String> seen) {
        switch (t) {
            case TObject o -> out.addAll(o.members());
            case TIntersection i -> i.types().forEach(p -> all(x.head(p), out, seen));
            case TRef r when x.symbol(r) != null && seen.add(r.name()) -> {
                var s = x.symbol(r);
                var with = x.bind(s, r.args());
                for (var d : s.decls()) switch (d) {
                    case DInterface i -> { add(i.members(), with, out); i.heritage().forEach(h -> all(x.head(Subst.apply(h, with)), out, seen)); }
                    case DClass k -> { add(k.members(), with, out); if (k.superClass() != null) all(x.head(Subst.apply(k.superClass(), with)), out, seen); }
                    case DTypeAlias a -> all(x.head(Subst.apply(a.type(), with)), out, seen);
                    default -> {}
                }
            }
            default -> {}
        }
    }

    static void add(List<TsMember> ms, Map<String, TsType> with, List<TsMember> out) { ms.forEach(m -> out.add(Subst.apply(m, with))); }

    TsType optional(TsType t, boolean optional) {
        if (!(t instanceof TObject o)) return t;
        return new TObject(o.members().stream().map(m -> m instanceof MProperty p ? new MProperty(p.doc(), p.mods(), p.name(), p.nameKind(), optional, p.type()) : m).toList());
    }

    TsType pick(TRef r) {
        var from = x.head(Ts.arg(r, 0));
        var keys = x.norm(Ts.arg(r, 1)).types();
        if (!isObject(from) || !keys.stream().allMatch(k -> Ts.isLiteral(k, LitKind.STRING))) {
            x.note("mapped-type");
            return isObject(from) ? from : Ts.ANY;
        }
        var names = keys.stream().map(k -> ((TLiteral) k).value()).collect(Collectors.toSet());
        var pick = r.name().equals("Pick");
        return new TObject(all(from).stream().filter(m -> Ts.nameOf(m) != null && names.contains(Ts.nameOf(m)) == pick).toList());
    }

    TsType record(TRef r) {
        var keys = x.norm(Ts.arg(r, 0)).types();
        if (keys.isEmpty() || !keys.stream().allMatch(k -> Ts.isLiteral(k, LitKind.STRING))) return new TRef("Record", List.of(Ts.STRING, Ts.arg(r, 1)));
        return new TObject(keys.stream().map(k -> property(((TLiteral) k).value(), false, Ts.arg(r, 1))).toList());
    }

    static TsMember property(String name, boolean optional, TsType type) { return new MProperty(null, Set.of(), name, NameKind.STRING, optional, type); }

    TsType mapped(TMapped m) {
        var optional = m.optionalMod() != null && !m.optionalMod().startsWith("-");
        if (m.in() instanceof TOperator k && k.op().equals("keyof")) {
            var from = x.head(k.type());
            if (isObject(from) && m.as() == null) {
                var props = all(from).stream().filter(p -> Ts.nameOf(p) != null).map(p -> property(Ts.nameOf(p), optional || Ts.isOptional(p), value(m, Ts.nameOf(p)))).toList();
                if (!props.isEmpty()) return new TObject(props);
            }
        }
        var keys = x.norm(m.in()).types();
        if (!keys.isEmpty() && m.as() == null && keys.stream().allMatch(k -> Ts.isLiteral(k, LitKind.STRING)))
            return new TObject(keys.stream().map(k -> property(((TLiteral) k).value(), optional, value(m, ((TLiteral) k).value()))).toList());
        if (m.as() != null || m.in() instanceof TOperator || !keys.stream().allMatch(k -> Ts.is(k, "string", "any"))) x.note("mapped-type");
        return Ts.ref("Record", Ts.STRING, Subst.apply(m.value(), Map.of(m.key(), Ts.STRING)));
    }

    static TsType value(TMapped m, String key) { return Subst.apply(m.value(), Map.of(m.key(), new TLiteral(LitKind.STRING, key))); }

    TsType indexed(TIndexed i) {
        var from = x.head(i.object());
        if (from instanceof TArray a) return x.head(a.element());
        if (Ts.isRef(from, "Record")) return x.head(Ts.arg((TRef) from, 1));
        var keys = x.norm(i.index()).types();
        if (isObject(from) && !keys.isEmpty() && keys.stream().allMatch(k -> Ts.isLiteral(k, LitKind.STRING))) {
            var found = keys.stream().map(k -> typeOf(from, ((TLiteral) k).value())).filter(Objects::nonNull).toList();
            if (!found.isEmpty()) return x.head(Ts.union(found));
        }
        x.note("indexed-access");
        return Ts.ANY;
    }

    TsType typeOf(TsType from, String name) {
        for (var m : all(from)) if (name.equals(Ts.nameOf(m))) return switch (m) {
            case MProperty p -> p.optional() ? Ts.union(List.of(p.type(), new TKeyword("undefined"))) : p.type();
            case MGetter g -> g.type();
            case MMethod f -> f.sig();
            default -> null;
        };
        return null;
    }
}
