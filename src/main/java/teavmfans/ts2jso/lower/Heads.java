package teavmfans.ts2jso.lower;

import module java.base;
import teavmfans.ts2jso.ast.*;

/** Evaluates a type until its outermost form is one the Java side knows; what cannot be evaluated stays as it is. */
final class Heads {
    static final int DEEPEST = 24, MOST_COMBINATIONS = 64;
    final Lowering x;
    final Map<TsType, Head> done = new HashMap<>();
    int depth;

    record Head(TsType type, Set<String> notes) {}

    Heads(Lowering x) { this.x = x; }

    TsType of(TsType t) {
        if (t == null) return Ts.ANY;
        if (t instanceof TKeyword || t instanceof TLiteral || t instanceof TArray || t instanceof TTuple || t instanceof TFunction || t instanceof TObject) return t;
        var seen = done.get(t);
        if (seen == null) {
            if (depth > DEEPEST) { x.note("too-deep"); return Ts.ANY; }
            var out = new TsType[1];
            depth++;
            var notes = x.collecting(() -> out[0] = eval(t));
            depth--;
            seen = new Head(out[0], notes);
            if (depth == 0 || !notes.contains("too-deep")) done.put(t, seen);
        }
        seen.notes.forEach(x::note);
        return seen.type;
    }

    TsType eval(TsType t) {
        return switch (t) {
            case TRef r -> ref(r);
            case TUnion u -> u.types().size() == 1 ? of(u.types().getFirst()) : u;
            case TIntersection i -> intersect(i.types().stream().map(this::of).toList());
            case TConditional c -> conditional(c);
            case TOperator o -> operator(o);
            case TIndexed i -> x.objects.indexed(i);
            case TMapped m -> x.objects.mapped(m);
            case TTemplate _ -> Ts.STRING;
            case TPredicate p -> p.asserts() ? Ts.VOID : Ts.BOOLEAN;
            default -> t;
        };
    }

    TsType ref(TRef r) {
        var s = x.program.symbol(r.name());
        if (s != null) return x.kind(s) == Kind.INLINE && s.has(DTypeAlias.class) ? of(x.kinds.body(s, r.args())) : r;
        var a = Ts.arg(r, 0);
        return switch (r.name()) {
            case "Partial" -> x.objects.optional(of(a), true);
            case "Required" -> x.objects.optional(of(a), false);
            case "Readonly", "NoInfer" -> of(a);
            case "NonNullable" -> Ts.union(x.norm(a).types());
            case "InstanceType" -> instance(a);
            case "Awaited" -> of(a) instanceof TRef p && p.name().equals("Promise") ? of(Ts.arg(p, 0)) : of(a);
            case "Exclude", "Extract" -> filter(a, Ts.arg(r, 1), r.name().equals("Extract"));
            case "Pick", "Omit" -> x.objects.pick(r);
            case "Record" -> x.objects.record(r);
            case "String", "Uppercase", "Lowercase", "Capitalize", "Uncapitalize" -> Ts.STRING;
            case "Number" -> Ts.NUMBER;
            case "Boolean" -> Ts.BOOLEAN;
            case "Object" -> Ts.ANY;
            default -> r;
        };
    }

    /** {@code InstanceType<typeof X>} is X. */
    TsType instance(TsType t) {
        if (t instanceof TQuery q) return of(new TRef(q.name(), q.args()));
        x.note("conditional-type");
        return Ts.ANY;
    }

    TsType filter(TsType from, TsType by, boolean keep) {
        var names = x.norm(by).types().stream().map(Ts::key).collect(Collectors.toSet());
        var n = x.norm(from);
        return n.types().stream().anyMatch(Subst::isVar) ? Ts.ANY : Ts.union(n.types().stream().filter(t -> names.contains(Ts.key(t)) == keep).toList());
    }

    TsType conditional(TConditional c) {
        TsType yes = of(c.then()), no = of(c.otherwise());
        if (Ts.is(yes, "never")) return no;
        if (Ts.is(no, "never") || Ts.key(yes).equals(Ts.key(no))) return yes;
        x.note("conditional-type");
        return Ts.ANY;
    }

    TsType operator(TOperator o) {
        return switch (o.op()) {
            case "keyof" -> Ts.STRING;
            case "readonly" -> of(o.type()) instanceof TArray a ? Ts.ref("ReadonlyArray", a.element()) : of(o.type());
            default -> Ts.SYMBOL;
        };
    }

    TsType intersect(List<TsType> parts) {
        if (parts.stream().anyMatch(t -> Ts.is(t, "never"))) return Ts.NEVER;
        var primitive = parts.stream().filter(Ts::isPrimitive).findFirst();
        if (primitive.isPresent()) return primitive.get();
        var distinct = new LinkedHashMap<String, TsType>();
        parts.stream().filter(t -> !Ts.isTop(t)).map(ObjectTypes::plainRecord).forEach(t -> distinct.putIfAbsent(Ts.key(t), t));
        var real = List.copyOf(distinct.values());
        if (real.isEmpty()) return Ts.ANY;
        if (real.size() == 1) return real.getFirst();
        for (var i = 0; i < real.size(); i++) if (isUnion(real.get(i))) return distribute(real, i);
        if (real.stream().anyMatch(t -> !x.objects.isObject(t))) {
            x.note("intersection-part");
            return intersect(real.stream().filter(x.objects::isObject).toList());
        }
        return new TIntersection(real);
    }

    boolean isUnion(TsType t) { return t instanceof TUnion || x.kind(t) == Kind.UNION; }

    TsType distribute(List<TsType> parts, int at) {
        var choices = x.norm(parts.get(at)).types();
        if (choices.size() > MOST_COMBINATIONS) { x.note("intersection-part"); return Ts.ANY; }
        return Ts.union(choices.stream().map(c -> {
            var one = new ArrayList<>(parts);
            one.set(at, of(c));
            return intersect(one);
        }).toList());
    }
}
