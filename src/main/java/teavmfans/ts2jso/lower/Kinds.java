package teavmfans.ts2jso.lower;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.scope.*;

/** Decides what each TypeScript name becomes. */
final class Kinds {
    final Lowering x;
    final Map<String, Kind> known = new HashMap<>();

    Kinds(Lowering x) { this.x = x; }

    Kind of(Symbol s) {
        var k = known.get(s.id());
        if (k != null) return k;
        known.put(s.id(), Kind.INLINE);
        k = decide(s);
        known.put(s.id(), k);
        return k;
    }

    Kind decide(Symbol s) {
        if (s.has(DClass.class) || constructorVar(s) != null) return Kind.CLASS;
        if (s.has(DInterface.class)) return iface(s);
        if (s.has(DTypeAlias.class)) return alias(s.first(DTypeAlias.class).type());
        if (s.has(DEnum.class)) return Kind.ENUM;
        return s.has(DFunction.class) || s.has(DVar.class) ? Kind.VALUE : Kind.NAMESPACE;
    }

    Kind iface(Symbol s) {
        var parts = s.all(DInterface.class);
        if (parts.stream().flatMap(i -> i.heritage().stream()).anyMatch(this::isClass)) return Kind.CLASS;
        var members = parts.stream().flatMap(i -> i.members().stream()).toList();
        return onlyCalls(members) && parts.stream().allMatch(i -> i.heritage().isEmpty()) ? Kind.FUNCTOR : Kind.INTERFACE;
    }

    boolean isClass(TsType t) {
        var s = x.symbol(t);
        return s != null ? of(s) == Kind.CLASS : t instanceof TRef r && LibTypes.isClass(r.name());
    }

    static boolean onlyCalls(List<TsMember> ms) { return !ms.isEmpty() && ms.stream().allMatch(m -> m instanceof MCall); }

    /** {@code declare var X: { new(...): X }}, the way lib.dom.d.ts writes a class. */
    static TObject constructorVar(Symbol s) {
        return s.all(DVar.class).stream().map(DVar::type).filter(TObject.class::isInstance).map(TObject.class::cast)
                .filter(o -> o.members().stream().anyMatch(MConstruct.class::isInstance)).findFirst().orElse(null);
    }

    Kind alias(TsType body) {
        if (body instanceof TFunction f && !f.construct()) return Kind.FUNCTOR;
        if (body instanceof TObject o && onlyCalls(o.members())) return Kind.FUNCTOR;
        var direct = body instanceof TRef r && x.program.symbol(r.name()) != null && x.kind(r) != Kind.INLINE;
        if (direct) return Kind.INLINE;
        var h = x.head(body);
        if (h instanceof TIntersection) return Kind.INTERFACE;
        if (ObjectTypes.plainRecord(h) != h) return Kind.INLINE;
        if (h instanceof TObject o && !o.members().isEmpty()) return Kind.INTERFACE;
        if (!(h instanceof TUnion)) return Kind.INLINE;
        var n = x.norm(h);
        if (n.types().size() > 1 && n.types().stream().allMatch(t -> Ts.isLiteral(t, LitKind.STRING) || Ts.isLiteral(t, LitKind.NUMBER))) return Kind.LITERALS;
        return n.types().size() > 1 ? Kind.UNION : Kind.INLINE;
    }

    /** An alias's type with its arguments filled in. */
    TsType body(Symbol s, List<TsType> args) { return Subst.apply(s.first(DTypeAlias.class).type(), x.bind(s, args)); }
}
