package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.lower.*;
import teavmfans.ts2jso.model.*;
import teavmfans.ts2jso.print.TypePrinter;

/** Methods and constructors, with all their overloads. */
final class Methods {
    final MemberMap map;
    final Lowering x;
    final Decls decls;
    final Signatures signatures;

    /**
     * @param ts the declaration as written, when it is not simply the name and the signature
     * @param place what its nameless parts are called after, when that is not the method: the declared function type it has
     */
    record Sig(TFunction f, String doc, boolean certain, String ts, Place place) {
        Sig(TFunction f, String doc, boolean certain) { this(f, doc, certain, null, null); }
    }

    Methods(MemberMap map) {
        this.map = map;
        this.x = map.x;
        this.decls = map.decls;
        this.signatures = new Signatures(decls.types);
    }

    void overloads(String name, List<Sig> sigs, Glue.Target target) {
        var id = map.id(name, target);
        var literalAt = literalParameter(sigs);
        var seen = new HashSet<String>();
        for (var s : sigs) {
            map.certain = s.certain;
            var plain = sigs.size() == 1 ? id : id + overload(s.f);
            var own = seen.add(plain) ? plain : plain + ": " + Ts.text(s.f.returns());
            var skip = decls.rules.skip(own, id);
            if (skip != null) { map.report.skip(own, skip, Ts.text(s.f), null); continue; }
            var java = new ArrayList<String>();
            var notes = x.collecting(() -> decls.types.numbersOf(() -> one(id, own, name, s, target, literalAt, java), map.d.id(), id, own));
            map.report.add(own, notes, s.ts != null ? s.ts : name + Ts.text(s.f), java, null);
        }
    }

    static String overload(TFunction f) { return f.params().stream().map(p -> (p.rest() ? "..." : "") + Ts.text(p.type()) + (p.optional() ? "?" : "")).collect(Collectors.joining(", ", "(", ")")); }

    void one(String id, String own, String name, Sig s, Glue.Target target, int literalAt, List<String> java) {
        var f = (TFunction) decls.override(own, s.f);
        var with = x.replaced(own, f.typeParams());
        var vars = new LinkedHashMap<String, String>();
        f.typeParams().stream().filter(p -> !with.containsKey(p.name())).forEach(p -> vars.put(p.name(), Names.variable(p.name())));
        var bare = new TFunction(List.of(), f.params(), f.returns(), false, false);
        var g = (TFunction) Subst.apply(bare, with);
        var like = decls.rules.callbacksOf(own, id);
        var at = (s.place != null ? s.place : map.p.at(like != null ? like : name)).with(vars);
        var literal = literalAt >= 0 && literalAt < g.params().size() && isLiteral(g.params().get(literalAt)) ? literalAt : -1;
        var asName = decls.rules.javaName(own, id);
        var javaName = asName != null ? asName : Names.method(literal < 0 ? name : name + Names.cap(((TLiteral) x.norm(g.params().get(literal).type()).first()).value()));
        var self = g.returns() != null && x.norm(g.returns()).single() && Ts.is(x.norm(g.returns()).first(), "this");
        var answer = javaName.equals("toString") && g.params().isEmpty() ? Ts.STRING : g.returns() == null ? Ts.ANY : g.returns();
        var read = decls.types.read(answer, false, at);
        if (decls.rules.asInt(own) && read.type().equals(JType.DOUBLE)) read = new Read(JType.INT, null);
        for (var args : signatures.expand(g, at, false, literal)) {
            for (var m : map.glue.call(decls.rules.runtimeName(id, map.js(name)), javaName, args, read, target)) {
                var used = Stream.concat(Stream.of(m.returns()), m.params().stream().map(JParam::type)).collect(Collectors.toList());
                map.add(m.id(own).self(self).typeVars(vars.values().stream().filter(v -> used.stream().anyMatch(t -> mentions(t, v))).toList()), s.doc, java);
            }
        }
    }

    /** {@code on("update", listener)} as {@code onUpdate(listener)}, for every event in a list and every method that takes them. */
    void events(String list, List<String> through) {
        var type = x.program().parse(decls.shapes.getOrDefault(map.d.pkg() + "." + list, list), map.d.id());
        var s = x.symbol(type);
        if (s == null && !(type instanceof TObject)) throw new IllegalArgumentException("patch: events of " + map.d.id() + ": there is no type " + list);
        var place = s == null ? map.p.named(map.d.pkg(), list) : map.p.named(Names.pkg(s.scope()), decls.of(s).name());
        for (var m : x.members(x.head(type))) for (var method : through) {
            var event = Ts.nameOf(m);
            if (event == null) continue;
            var id = map.id(method, Glue.Target.OBJECT) + "(" + TypePrinter.quote(event) + ")";
            var sig = new TFunction(List.of(), List.of(new Param(Set.of(), "name", new TLiteral(LitKind.STRING, event), false, false), new Param(Set.of(), event, MemberMap.typeOf(m), false, false)), Ts.VOID, false, false);
            var java = new ArrayList<String>();
            map.certain = false;
            map.report.add(id, x.collecting(() -> decls.types.numbersOf(() -> one(id, id, method, new Sig(sig, MemberMap.docOf(List.of(m)), false, null, place), Glue.Target.OBJECT, 0, java), map.d.id(), id)), method + Ts.text(sig), java, null);
        }
    }

    static boolean mentions(JType t, String v) { return t.name().equals(v) || t.args().stream().anyMatch(a -> mentions(a, v)); }

    boolean isLiteral(Param p) { return !p.optional() && p.type() != null && x.norm(p.type()).single() && Ts.isLiteral(x.norm(p.type()).first(), LitKind.STRING); }

    /** Overloads told apart only by a fixed string (get(key, "json"), get(key, "text")) and answering differently: where that string stands, or -1. */
    int literalParameter(List<Sig> sigs) {
        var most = sigs.stream().mapToInt(s -> s.f.params().size()).max().orElse(0);
        for (var i = 0; i < most; i++) {
            var at = i;
            var withLiteral = sigs.stream().filter(s -> at < s.f.params().size() && isLiteral(s.f.params().get(at))).toList();
            var values = withLiteral.stream().map(s -> Ts.key(s.f.params().get(at).type())).distinct().count();
            var answers = withLiteral.stream().map(s -> Ts.key(s.f.returns())).distinct().count();
            if (values > 1 && answers > 1) return i;
        }
        return -1;
    }

    void constructors(List<MConstruct> all) {
        if (map.d.kind() != DeclKind.CLASS || map.d.isAbstract()) return;
        var id = map.d.id() + ".new";
        if (all.isEmpty()) { inherit(); return; }
        for (var c : all) {
            var own = all.size() == 1 ? id : id + overload(c.sig());
            var java = new ArrayList<String>();
            var notes = x.collecting(() -> decls.types.numbersOf(() -> {
                var f = (TFunction) Subst.apply(new TFunction(List.of(), c.sig().params(), Ts.VOID, false, false), x.replaced(own, c.sig().typeParams()));
                for (var args : signatures.expand(f, map.p.at("New"), true, -1)) {
                    if (args.stream().anyMatch(a -> decls.fillsMissing(a.type()))) x.note("undefined-in-callback");
                    map.add(Glue.shape(args, new Read(JType.VOID, null), Glue.Target.OBJECT).kind(MethodKind.CONSTRUCTOR).name(map.d.name()).id(own), c.doc(), java);
                }
            }, map.d.id(), id, own));
            map.report.add(own, notes, Ts.text(c.sig()), java, null);
        }
    }

    /** A class without a constructor of its own has its parent's. */
    void inherit() {
        var up = decls.get(map.d.superClass());
        if (up != null) up.methods().stream().filter(m -> m.kind() == MethodKind.CONSTRUCTOR)
                .forEach(m -> map.d.methods().add(new JMethod().kind(MethodKind.CONSTRUCTOR).id(map.d.id() + ".new").name(map.d.name()).params(m.params()).varargs(m.varargs())));
        if (map.d.methods().stream().noneMatch(m -> m.params().isEmpty())) map.d.methods().add(new JMethod().kind(MethodKind.CONSTRUCTOR).id(map.d.id() + ".new").name(map.d.name()));
    }
}
