package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.lower.*;
import teavmfans.ts2jso.model.*;

/** Union types: one Java record per member, each with a test that JavaScript can really answer. */
final class Unions {
    static final String IS = "{teavmfans.ts2jso.runtime.Is}";
    static final int ARRAY = 1, INSTANCE = 2, FUNCTION = 3, VIEW = 4, TAGGED = 5, ASYNC = 6, ITERABLE = 7, NODE = 8, REST = 9;
    final TypeMap types;
    final Lowering x;
    final Decls decls;
    final Map<String, JType> byMembers = new HashMap<>();

    record Member(JCase shape, int rank, int depth) {}

    Unions(TypeMap types) {
        this.types = types;
        this.x = types.x;
        this.decls = types.decls;
    }

    /** The Java type of each member; nameless object types are called after the union and what sets them apart. */
    Map<TsType, JType> members(Norm n, Place p) {
        var base = base(n, p);
        var tags = Tags.of(x, n.types(), tagRule(n));
        var nameless = n.types().stream().filter(t -> isNameless(t) || t instanceof TFunction).count();
        var named = n.alias() != null && n.types().size() > 1;
        var out = new LinkedHashMap<TsType, JType>();
        for (var t : n.types()) {
            var at = t instanceof TFunction && named ? base.at("Function")
                    : !isNameless(t) || nameless < 2 && !named ? base
                    : base.at(tags != null && tags.label(t) != null ? tags.label(t) : ownProperty(t, n.types()));
            out.put(t, TypeMap.primitive(List.of(t)) != null ? TypeMap.primitive(List.of(t)) : types.reference(t, at));
        }
        return out;
    }

    static boolean isNameless(TsType t) { return t instanceof TObject || t instanceof TIntersection; }
    String tagRule(Norm n) { return n.alias() == null ? null : decls.rules.tag(n.alias()); }

    Place base(Norm n, Place p) {
        if (n.alias() == null) return p;
        var s = x.program().symbol(n.alias());
        return p.named(Names.pkg(s.scope()), Names.type(s.scope().shownName(s.name())));
    }

    /** What tells a nameless member from the others in its name: a required property only it has, or any such property, or at last its place. */
    String ownProperty(TsType t, List<TsType> all) {
        var others = all.stream().filter(o -> o != t).flatMap(o -> x.members(o).stream()).map(Ts::nameOf).collect(Collectors.toSet());
        var own = x.members(t).stream().filter(m -> Ts.nameOf(m) != null && !others.contains(Ts.nameOf(m))).sorted(Comparator.comparing(Ts::isOptional)).toList();
        return own.isEmpty() ? "Option" + (all.indexOf(t) + 1) : Ts.nameOf(own.getFirst());
    }

    /** The sealed type for a union, or null when some members cannot be told apart at run time. */
    JType type(Norm n, Place p) {
        var key = n.alias() != null ? n.alias() : n.types().stream().map(Ts::key).sorted().collect(Collectors.joining("|"));
        if (byMembers.containsKey(key)) return byMembers.get(key);
        byMembers.put(key, null);
        var open = new Place(p.pkg(), p.path(), Map.of(), null);
        var cases = cases(n, open);
        if (cases == null) return null;
        var labels = cases.stream().map(c -> Names.label(c.type())).sorted().toList();
        var joined = String.join("Or", labels);
        var base = base(n, open);
        var d = new JDecl().kind(DeclKind.UNION).cases(cases);
        if (n.alias() != null) decls.register(d.id(n.alias()).pkg(base.pkg()).name(base.path()), x.program().symbol(n.alias()));
        else {
            var at = decls.home(p);
            var root = decls.library(at.pkg()).root();
            if (n.types().stream().filter(Unions::isNameless).count() > 1) decls.register(d.id(decls.localId(at.pkg(), at.path())).pkg(at.pkg()).name(at.path()), null);
            else decls.register(d.id(decls.localId(root, joined)).pkg(root).name(joined.length() <= 60 && !decls.isTaken(root, joined) ? joined : decls.free(root, p.path())), null);
        }
        byMembers.put(key, d.type());
        return d.type();
    }

    List<JCase> cases(Norm n, Place p) {
        var tags = Tags.of(x, n.types(), tagRule(n));
        var found = new LinkedHashMap<String, Member>();
        for (var e : members(n, p).entrySet()) {
            var m = member(e.getKey(), e.getValue(), tags);
            var same = found.get(m.shape.name());
            if (same == null) found.put(m.shape.name(), m);
            else if (!same.shape.type().equals(m.shape.type()) || !Objects.equals(same.shape.test(), m.shape.test())) {
                if (!same.shape.type().name().equals(m.shape.type().name()) || !Objects.equals(same.shape.test(), m.shape.test())) return null;
                same.shape.type(JType.of(m.shape.type().name(), m.shape.type().args().stream().map(_ -> JType.JS).toList()));
            }
        }
        var tests = found.values().stream().map(m -> String.valueOf(m.shape.test())).toList();
        if (found.size() < 2 || new HashSet<>(tests).size() < tests.size()) return null;
        return found.values().stream().sorted(Comparator.comparingInt(Member::rank).thenComparing(m -> -m.depth)).map(Member::shape).toList();
    }

    Member member(TsType t, JType java, Tags tags) {
        var c = new JCase().type(java);
        if (Ts.isString(t)) return new Member(c.name("Str").test(IS + ".string(js)"), 0, 0);
        if (Ts.isNumber(t)) return new Member(c.name("Num").test(IS + ".number(js)"), 0, 0);
        if (Ts.isBoolean(t)) return new Member(c.name("Bool").test(IS + ".bool(js)"), 0, 0);
        if (Ts.isBigint(t)) return new Member(c.name("Big").test(IS + ".bigint(js)"), 0, 0);
        c.name("Of" + Names.label(java));
        if (t instanceof TArray || t instanceof TTuple) return new Member(c.test(IS + ".array(js)"), ARRAY, 0);
        if (decls.isFunctor(java) || java.equals(JType.JS_FUNCTION)) return new Member(c.test(IS + ".function(js)"), FUNCTION, 0);
        var tagged = tags == null ? null : tags.test(t);
        if (tagged != null) return new Member(c.test(tagged), TAGGED, 0);
        var lib = t instanceof TRef r && x.symbol(r) == null ? LibTypes.get(r.name()) : null;
        if (lib != null && lib.test() != null) {
            if (lib.test().equals("instanceof")) return new Member(c.test("js instanceof {" + lib.java() + "}"), INSTANCE, 0);
            var rank = switch (lib.test()) { case "array" -> ARRAY; case "function" -> FUNCTION; case "view", "element", "text", "document", "fragment" -> VIEW; case "node" -> NODE; case "asyncIterable" -> ASYNC; default -> ITERABLE; };
            return new Member(c.test(IS + "." + lib.test() + "(js)"), rank, 0);
        }
        var d = decls.get(java);
        if (d != null && d.kind() == DeclKind.CLASS && !d.transparent()) return new Member(c.test("js instanceof {" + java.name() + "}"), INSTANCE, decls.depth(d));
        return new Member(c, REST, 0);
    }
}
