package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.lower.*;
import teavmfans.ts2jso.model.JType;

import static teavmfans.ts2jso.model.JType.*;

/** TypeScript types as Java types, by where the value goes: from JavaScript, to JavaScript, or inside a type argument. */
final class TypeMap {
    final Lowering x;
    final Decls decls;
    final Unions unions;
    /** Whether the numbers of the declaration at hand are int. */
    boolean whole;

    TypeMap(Lowering x, Decls decls) {
        this.x = x;
        this.decls = decls;
        this.unions = new Unions(this);
    }

    /** Does something with the rule for numbers that holds for a declaration. */
    void numbersOf(Runnable action, String... ids) {
        var before = whole;
        whole = decls.rules.whole(ids);
        try { action.run(); } finally { whole = before; }
    }

    JType number() { return whole ? INT : DOUBLE; }

    Read read(TsType t, boolean optional, Place p) {
        var n = x.norm(t);
        var missing = optional || n.isUndefined() || n.single() && Ts.isTop(n.first());
        if (n.types().isEmpty()) return new Read(VOID, null);
        var simple = primitive(n.types());
        if (STRING.equals(simple)) return new Read(STRING, missing ? Read.JS + ".str(%s)" : null);
        if (DOUBLE.equals(simple)) return !n.isNull() && !missing ? new Read(number(), null) : whole ? new Read(BOXED_INT, Read.JS + ".integer(%s)") : new Read(BOXED_DOUBLE, Read.JS + ".num(%s)");
        if (BOOLEAN.equals(simple)) return n.isNull() || missing ? new Read(BOXED_BOOLEAN, Read.JS + ".bool(%s)") : new Read(BOOLEAN, null);
        if (!n.single()) {
            var u = unions.type(n, p);
            if (u != null) return new Read(u, "{" + u.name() + "}.from(%s)");
            x.note("union-no-test");
        }
        return new Read(n.single() ? reference(n.first(), p) : JS, missing ? "%s" : null);
    }

    /** String, double or boolean when every member is that primitive; null otherwise. */
    static JType primitive(List<TsType> types) {
        if (types.stream().allMatch(Ts::isString)) return STRING;
        if (types.stream().allMatch(Ts::isNumber)) return DOUBLE;
        return types.stream().allMatch(Ts::isBoolean) ? BOOLEAN : null;
    }

    /** The Java types one parameter may take, an overload for each. */
    List<JType> write(TsType t, Place p) {
        var n = x.norm(t);
        if (n.types().isEmpty()) return List.of(JS);
        var out = new LinkedHashMap<String, JType>();
        var members = unions.members(n, p);
        var callable = members.values().stream().anyMatch(decls::isFunctor);
        members.forEach((ts, java) -> {
            if (callable && members.size() > 1 && isHandlerObject(ts)) x.note("handler-object");
            else out.merge(java.erased(), open(java), (a, b) -> a.equals(b) ? a : JType.of(a.name(), a.args().stream().map(_ -> ANY_ARG).toList()));
        });
        if (n.isNull() && out.values().stream().allMatch(JType::isPrimitive)) x.note("null-parameter");
        return DOUBLE.equals(primitive(n.types())) ? List.of(number()) : List.copyOf(out.values());
    }

    /**
     * Promise<any> as a parameter takes a promise of whatever: JSPromise<?>, since JSPromise<JSObject> would refuse a JSPromise<Response>.
     * The same one level down: a list of Plugin<any> takes a list of any plugins, JSArrayReader<? extends Plugin<?>>.
     */
    static JType open(JType t) {
        return t.args().stream().noneMatch(TypeMap::holdsAny) ? t : JType.of(t.name(), t.args().stream().map(a -> a.equals(JS) ? ANY_ARG : holdsAny(a) ? JType.anyOf(open(a)) : a).toList());
    }

    static boolean holdsAny(JType t) { return t.equals(JS) || t.args().stream().anyMatch(TypeMap::holdsAny); }

    boolean isHandlerObject(TsType t) { return x.kind(t) == Kind.INTERFACE && x.members(t).stream().allMatch(MMethod.class::isInstance); }

    /** One parameter type that takes all members: the union type when there is one. */
    JType writeWhole(TsType t, Place p) {
        var n = x.norm(t);
        var u = n.single() ? null : unions.type(n, p);
        if (u == null) x.note("parameter-widened");
        return u == null ? JS : u;
    }

    JType arg(TsType t, Place p) {
        var n = x.norm(t);
        if (n.types().isEmpty()) return JS_UNDEFINED;
        var simple = primitive(n.types());
        if (simple != null) return simple.equals(STRING) ? JS_STRING : simple.equals(DOUBLE) ? JS_NUMBER : JS_BOOLEAN;
        if (!n.single()) {
            unions.type(n, p);
            x.note("union-in-type-argument");
            return JS;
        }
        var r = reference(n.first(), p);
        if (!decls.isFunctor(r)) return r;
        decls.converted(r, p.pkg());
        x.note("function-in-type-argument");
        return JS_FUNCTION;
    }

    /** The Java type of one type that is neither a union nor string, number or boolean. */
    JType reference(TsType t, Place p) {
        return switch (t) {
            case TKeyword k when k.name().equals("this") -> p.self() == null ? JS : p.self();
            case TKeyword k when k.name().equals("symbol") -> JS_SYMBOL;
            case TKeyword k when k.name().equals("bigint") -> JS_BIGINT;
            case TLiteral l -> l.kind() == LitKind.BIGINT ? JS_BIGINT : l.kind() == LitKind.STRING ? STRING : l.kind() == LitKind.NUMBER ? DOUBLE : BOOLEAN;
            case TRef r when Subst.isVar(r) -> p.vars().containsKey(r.name().substring(1)) ? JType.of(p.vars().get(r.name().substring(1))) : JS;
            case TRef r -> named(r, p);
            case TArray a -> JType.of("org.teavm.jso.core.JSArray", arg(a.element(), p));
            case TTuple tu -> tuple(tu, p);
            case TFunction f when f.construct() -> classValue();
            case TFunction f -> decls.functor(f, p);
            case TQuery q -> query(q, p);
            case TObject o -> object(o, p);
            case TIntersection _ -> decls.anonymous(t, p);
            case TImportType _ -> { x.note("import-type"); yield JS; }
            default -> JS;
        };
    }

    JType classValue() { x.note("class-value"); return JS_FUNCTION; }

    JType named(TRef r, Place p) {
        var s = x.symbol(r);
        if (s != null) {
            if (x.kind(s) == Kind.ENUM) return decls.enumType(s);
            if (x.kind(s) == Kind.VALUE || x.kind(s) == Kind.NAMESPACE) return JS;
            var with = x.bind(s, r.args());
            return JType.of(decls.of(s).fullName(), x.kept(s).stream().map(k -> arg(with.get(k.name()), p.at(k.name()))).toList());
        }
        var lib = LibTypes.get(r.name());
        if (lib == null) { x.note("unresolved:" + r.name()); return JS; }
        if (lib.nearest()) x.note("nearest-lib-type");
        var first = r.name().equals("Record") ? 1 : 0;
        return JType.of(lib.java(), IntStream.range(0, lib.arity()).mapToObj(i -> arg(Ts.arg(r, first + i), p)).toList());
    }

    JType tuple(TTuple t, Place p) {
        var types = t.elements().stream().map(e -> arg(e.type(), p)).distinct().toList();
        if (types.size() != 1) x.note("tuple");
        return JType.of("org.teavm.jso.core.JSArray", types.size() == 1 ? types.getFirst() : JS);
    }

    JType object(TObject o, Place p) {
        if (o.members().size() == 1 && o.members().getFirst() instanceof MIndex i) return JType.of("teavmfans.ts2jso.runtime.JSRecord", arg(i.type(), p));
        if (o.members().stream().allMatch(MCall.class::isInstance)) return o.members().isEmpty() ? JS : decls.functor(((MCall) o.members().getFirst()).sig(), p);
        if (o.members().stream().allMatch(MConstruct.class::isInstance)) return classValue();
        return decls.anonymous(o, p);
    }

    JType query(TQuery q, Place p) {
        var s = x.program().symbol(q.name());
        if (s == null || x.kind(s) == Kind.CLASS) return classValue();
        var f = s.first(DFunction.class);
        if (f != null) return decls.functor(f.sig(), p);
        var v = s.first(DVar.class);
        if (v != null && v.type() != null && x.norm(v.type()).single()) return reference(x.norm(v.type()).first(), p);
        return classValue();
    }
}
