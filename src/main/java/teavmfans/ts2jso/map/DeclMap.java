package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.lower.*;
import teavmfans.ts2jso.model.*;
import teavmfans.ts2jso.patch.Rules;
import teavmfans.ts2jso.print.TypePrinter;
import teavmfans.ts2jso.report.Report;
import teavmfans.ts2jso.scope.Symbol;

/** Turns whole declarations into Java types: first the head (name, parents), later the members. */
final class DeclMap {
    final Lowering x;
    final Report report;
    final Decls decls;
    final Map<String, Set<String>> headNotes = new HashMap<>();

    DeclMap(Lowering x, Rules rules, Report report) {
        this.x = x;
        this.report = report;
        this.decls = new Decls(x, rules, this);
    }

    void declare(JDecl d, Symbol s, Place p) {
        if (d.kind() == DeclKind.FUNCTOR) { decls.pending.put(d.fullName(), () -> functorOf(d, s, p)); return; }
        if (d.kind() == DeclKind.CONSTANTS) { constants(d, s); return; }
        declare(d, () -> Parts.of(x, s), p);
        if (d.kind() != DeclKind.CLASS) return;
        var elsewhere = decls.rules.runtimeName(s.id());
        d.jsName(elsewhere != null ? elsewhere : s.scope().jsPath() + s.scope().exportName(s.name())).module(elsewhere != null ? null : s.scope().module());
    }

    void declare(JDecl d, TsType nameless, Place p) { declare(d, () -> Parts.of(x, nameless), p); }

    void declare(JDecl d, Supplier<Parts> source, Place p) {
        var parts = new Parts[1];
        headNotes.put(d.fullName(), x.collecting(() -> {
            parts[0] = source.get();
            new Heritage(this, d, p).apply(parts[0]);
        }));
        decls.pending.put(d.fullName(), () -> members(d, parts[0], p));
    }

    void members(JDecl d, Parts parts, Place p) {
        var notes = new TreeSet<>(headNotes.getOrDefault(d.fullName(), Set.of()));
        notes.addAll(x.collecting(() -> {
            var heritage = new Heritage(this, d, p);
            heritage.fillParents();
            heritage.dropClashingParents(parts);
            d.data(heritage.isData(parts));
            new MemberMap(this, d, p).run(parts);
            if (d.kind() == DeclKind.CLASS || d.data()) new Inheritance(decls, d).narrowSelf();
            if (d.kind() == DeclKind.CLASS && !d.isAbstract()) new Inheritance(decls, d).implementMissing();
        }));
        report.add(d.id(), notes, null, List.of(d.fullName()), d.line());
    }

    void functorOf(JDecl d, Symbol s, Place p) {
        var with = x.replaced(s.id(), x.params(s));
        var alias = s.first(DTypeAlias.class);
        var iface = s.first(DInterface.class);
        var body = alias != null ? alias.type() : new TObject(iface.members());
        var f = body instanceof TFunction g ? g : ((MCall) ((TObject) body).members().getFirst()).sig();
        var g = (TFunction) Subst.apply(f, with);
        var made = new JMethod[1];
        var notes = x.collecting(() -> made[0] = callbackMethod(g, p));
        callback(d.doc(alias != null ? alias.doc() : iface.doc()).line(alias != null ? alias.line() : iface.line()), g, made[0], notes);
    }

    /** A function type: an interface with one method, which a lambda implements. */
    void callback(JDecl d, TFunction f, JMethod m, Set<String> notes) {
        d.methods().add(m.id(d.id()));
        if (f.params().stream().anyMatch(a -> !a.rest() && (a.optional() || x.norm(a.type()).isUndefined()))) d.fillsUpTo(m.params().size());
        report.add(d.id(), notes, Ts.text(f), List.of(d.fullName()), d.line());
    }

    JMethod callbackMethod(TFunction f, Place p) {
        var made = new JMethod[1];
        decls.types.numbersOf(() -> made[0] = callback(f, p), decls.localId(p.pkg(), p.path()));
        return made[0];
    }

    JMethod callback(TFunction f, Place p) {
        var params = new ArrayList<JParam>();
        for (var a : f.params()) {
            if (a.name().equals("this")) continue;
            if (a.rest()) { x.note("rest-in-callback"); continue; }
            var name = Names.param(a.name(), params.size());
            params.add(JParam.of(name, incoming(a.type(), a.optional(), p.at(name))));
        }
        return new JMethod().kind(MethodKind.CALLBACK).name("call").jsName("call").params(params).returns(outgoing(f.returns(), p.at("Result")));
    }

    /** A callback's parameter: TeaVM hands it over as it is, so what needs a conversion stays a JavaScript value. */
    JType incoming(TsType t, boolean optional, Place p) {
        var n = x.norm(t);
        var r = decls.types.read(t, optional, p);
        if (r.glue() == null || r.type().equals(JType.JS)) return r.type().equals(JType.VOID) ? JType.JS : r.type();
        if (n.single() && TypeMap.primitive(n.types()) == null) return r.type();
        x.note(n.single() || TypeMap.primitive(n.types()) != null ? "undefined-in-callback" : "union-in-callback");
        return JType.JS;
    }

    /** What a Java callback returns: one fitting member of the original type is enough, and a promise covers both ways of answering. */
    JType outgoing(TsType t, Place p) {
        var n = x.norm(t == null ? Ts.VOID : t);
        if (n.types().isEmpty()) return JType.VOID;
        var promise = n.types().stream().filter(u -> Ts.isRef(u, "Promise")).findFirst().orElse(null);
        if (promise != null) return n.single() && n.missing() ? JType.of("org.teavm.jso.core.JSPromise", JType.ANY_ARG) : decls.types.reference(promise, p);
        var simple = TypeMap.primitive(n.types());
        if (JType.DOUBLE.equals(simple) && (n.isNull() || n.isUndefined())) { x.note("undefined-in-callback"); return JType.JS_NUMBER; }
        if (simple != null) return simple.equals(JType.DOUBLE) ? decls.types.number() : simple;
        if (n.single()) return decls.types.reference(n.first(), p);
        x.note("union-in-callback");
        return JType.JS;
    }

    void constants(JDecl d, Symbol s) {
        var alias = s.first(DTypeAlias.class);
        var names = new HashSet<String>();
        if (alias != null) {
            var values = x.norm(alias.type()).types().stream().map(TLiteral.class::cast).toList();
            d.doc(alias.doc()).line(alias.line()).constantType(values.getFirst().kind() == LitKind.STRING ? JType.STRING : JType.DOUBLE);
            values.forEach(v -> constant(d, names, v.value(), v.kind() == LitKind.STRING ? TypePrinter.quote(v.value()) : v.value()));
        } else {
            var members = s.all(DEnum.class).stream().flatMap(e -> e.members().stream()).toList();
            var first = s.first(DEnum.class);
            var text = members.stream().anyMatch(m -> m.init() != null && m.init().matches("[\"'].*"));
            d.doc(first.doc()).line(first.line()).constantType(text ? JType.STRING : JType.DOUBLE);
            var next = 0;
            for (var m : members) {
                var init = m.init() == null ? String.valueOf(next) : m.init();
                if (init.matches("-?\\d+")) next = Integer.parseInt(init) + 1;
                constant(d, names, m.name(), text ? TypePrinter.quote(init.replaceAll("^[\"']|[\"']$", "")) : init);
            }
        }
        report.add(d.id(), Set.of(), alias == null ? null : Ts.text(alias.type()), List.of(d.fullName()), d.line());
    }

    static void constant(JDecl d, Set<String> names, String name, String value) {
        var n = Names.constant(name);
        while (!names.add(n)) n += "_";
        d.constants().add(new JConstant().name(n).value(value));
    }
}
