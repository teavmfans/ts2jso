package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.lower.*;
import teavmfans.ts2jso.model.*;
import teavmfans.ts2jso.report.Report;

/** The members of one type. */
final class MemberMap {
    static final Map<String, String> SYMBOLS = Map.of("Symbol.iterator", "teavmfans.ts2jso.runtime.JSIterable",
            "Symbol.asyncIterator", "teavmfans.ts2jso.runtime.JSAsyncIterable", "Symbol.dispose", "teavmfans.ts2jso.runtime.JSDisposable");
    final Lowering x;
    final Report report;
    final Decls decls;
    final JDecl d;
    final Place p;
    final Adder adder;
    final Methods methods;
    final Glue glue;
    boolean certain;
    /** JavaScript names that are not the ones to call a member by in Java: a function exported as "default". */
    final Map<String, String> jsNames = new HashMap<>();

    MemberMap(DeclMap map, JDecl d, Place p) {
        this.x = map.x;
        this.report = map.report;
        this.decls = map.decls;
        this.d = d;
        this.p = p;
        this.adder = new Adder(x, decls, d);
        this.glue = new Glue(decls, decls.library(d.pkg()).root());
        this.methods = new Methods(this);
    }

    void run(Parts parts) {
        if (!parts.hiddenConstructor) methods.constructors(parts.constructors);
        members(parts.instance, Glue.Target.OBJECT);
        members(parts.statics, Glue.Target.CLASS);
        var events = decls.rules.events(d.id());
        if (!events.isEmpty()) methods.events(events.getFirst(), events.subList(1, events.size()));
    }

    void members(List<TsMember> ms, Glue.Target target) {
        var groups = new LinkedHashMap<String, List<TsMember>>();
        for (var m : ms) {
            var name = Ts.nameOf(m);
            if (name == null || kindOf(m) == NameKind.COMPUTED) special(m);
            else if (!hidden(m, target)) groups.computeIfAbsent(name, _ -> new ArrayList<>()).add(m);
        }
        groups.forEach((name, all) -> {
            if (all.getFirst() instanceof MMethod f && !(d.data() && f.optional())) methods.overloads(name, all.stream().filter(MMethod.class::isInstance).map(MMethod.class::cast).map(m -> new Methods.Sig(m.sig(), m.doc(), !m.optional() && !m.mods().contains(Modifier.ABSTRACT))).toList(), target);
            else {
                certain = false;
                property(name, all, target);
            }
        });
    }

    String js(String name) { return jsNames.getOrDefault(name, name); }

    String id(String name, Glue.Target target) { return d.id() + (target == Glue.Target.CLASS ? "::" : ".") + name; }

    static NameKind kindOf(TsMember m) {
        return switch (m) {
            case MProperty p -> p.nameKind();
            case MMethod f -> f.nameKind();
            case MGetter g -> g.nameKind();
            case MSetter s -> s.nameKind();
            default -> null;
        };
    }

    boolean hidden(TsMember m, Glue.Target target) {
        var mods = Parts.mods(m);
        var why = kindOf(m) == NameKind.PRIVATE || mods.contains(Modifier.PRIVATE) ? "private" : mods.contains(Modifier.PROTECTED) ? "protected" : null;
        if (why != null) report.skip(id(Ts.nameOf(m), target), why, text(m), null);
        return why != null;
    }

    static String text(TsMember m) { return Ts.text(m); }

    /** Index signatures and members named by a symbol: the iterable kinds become a parent interface. */
    void special(TsMember m) {
        if (m instanceof MIndex i) {
            var notes = x.collecting(() -> {
                if (Ts.isNumber(x.head(i.params().getFirst().type()))) x.note("number-index");
                else if (d.isInterface()) d.interfaces().add(JType.of("teavmfans.ts2jso.runtime.JSRecord", decls.types.arg(i.type(), p)));
                else x.note("index-signature");
            });
            report.add(d.id() + ".[index]", notes, text(m), List.of(), null);
            return;
        }
        var symbol = Ts.nameOf(m);
        var parent = symbol == null ? null : SYMBOLS.get(symbol);
        if (parent == null) { report.skip(d.id() + "." + (symbol == null ? m instanceof MCall ? "()" : "new()" : "[" + symbol + "]"), symbol == null ? "call-signature" : "symbol-member", text(m), null); return; }
        var notes = x.collecting(() -> {
            var made = m instanceof MMethod f ? x.head(f.sig().returns()) : Ts.ANY;
            var type = parent.endsWith("JSDisposable") ? JType.of(parent) : JType.of(parent, made instanceof TRef r && !r.args().isEmpty() ? decls.types.arg(r.args().getFirst(), p) : JType.JS);
            if (d.interfaces().stream().noneMatch(i -> i.name().equals(parent)) && adder.inherited.values().stream().noneMatch(f -> f.owner().interfaces().stream().anyMatch(i -> i.name().equals(parent)))) d.interfaces().add(type);
        });
        report.add(d.id() + ".[" + symbol + "]", notes, text(m), List.of(parent), null);
    }

    void property(String name, List<TsMember> all, Glue.Target target) {
        var id = id(name, target);
        var skip = decls.rules.skip(id, id);
        if (skip != null) { report.skip(id, skip, text(all.getFirst()), null); return; }
        var first = all.getFirst();
        var type = decls.override(id, all.stream().map(MemberMap::typeOf).filter(Objects::nonNull).findFirst().orElse(Ts.ANY));
        if (Ts.is(x.head(type), "never")) { report.skip(id, "never", text(first), null); return; }
        var optional = Ts.isOptional(first);
        var readOnly = all.stream().noneMatch(MSetter.class::isInstance) && (first instanceof MGetter || Parts.mods(first).contains(Modifier.READONLY));
        var java = new ArrayList<String>();
        var notes = x.collecting(() -> decls.types.numbersOf(() -> {
            var at = p.at(name);
            var asName = decls.rules.javaName(id, id);
            var javaName = asName != null ? asName : Names.method(name);
            var f = callable(type, optional);
            if (f != null) {
                var named = x.symbol(x.norm(type).first());
                methods.overloads(name, List.of(new Methods.Sig(f, first instanceof MProperty q ? q.doc() : null, false, text(first), named == null ? null : p.named(Names.pkg(named.scope()), Names.type(named.scope().shownName(named.name()))))), target);
                if (named != null && !d.data() && d.methods().stream().noneMatch(m -> m.key().equals(javaName + "()")))
                    glue.reader(decls.rules.runtimeName(id, js(name)), javaName, new Read(decls.types.reference(x.norm(type).first(), at), null), target).forEach(m -> add(m.id(id), "/** The function itself, to hand it on. */", java));
                if (!d.data()) return;
            } else {
                var r = decls.types.read(type, optional, at);
                if (r.type().equals(JType.VOID)) r = new Read(JType.JS, "%s");
                if (decls.rules.asInt(id)) r = r.glue() == null ? new Read(JType.INT, null) : new Read(JType.BOXED_INT, Read.JS + ".integer(%s)");
                glue.reader(decls.rules.runtimeName(id, js(name)), javaName, r, target).forEach(m -> add(m.id(id), docOf(all), java));
            }
            if (readOnly && !d.data() || target != Glue.Target.OBJECT) return;
            for (var t : writable(type, at)) add(glue.writer(decls.rules.runtimeName(id, js(name)), javaName, decls.rules.asInt(id) && t.equals(JType.DOUBLE) ? JType.INT : t, d.data() ? p.self() : null).id(id), null, java);
        }, d.id(), id));
        if (java.isEmpty() && callable(type, optional) != null) return;
        report.add(id, notes, text(first), java, null);
    }

    List<JType> writable(TsType type, Place at) {
        var all = decls.types.write(type, at);
        return all.size() <= Signatures.MOST ? all : Stream.concat(all.stream().filter(t -> t.isPrimitive() || t.equals(JType.STRING)), Stream.of(decls.types.writeWhole(type, at))).toList();
    }

    void add(JMethod m, String doc, List<String> java) {
        var text = adder.add(m.doc(doc).certain(certain));
        if (text != null && !m.isPrivate()) java.add(text);
    }

    /** A property that always holds a function is a method as far as a caller can tell. */
    TFunction callable(TsType t, boolean optional) {
        var n = x.norm(t);
        if (optional || n.missing() || !n.single()) return null;
        if (n.first() instanceof TFunction f && !f.construct()) return f;
        var s = x.symbol(n.first());
        if (s == null || x.kind(s) != Kind.FUNCTOR) return null;
        var alias = s.first(DTypeAlias.class);
        return alias != null && alias.type() instanceof TFunction f ? (TFunction) Subst.apply(f, x.bind(s, ((TRef) n.first()).args())) : null;
    }

    static TsType typeOf(TsMember m) {
        return switch (m) {
            case MProperty q -> q.type();
            case MGetter g -> g.type();
            case MSetter s -> s.param() == null ? null : s.param().type();
            case MMethod f -> f.sig();
            default -> null;
        };
    }

    static String docOf(List<TsMember> all) {
        return all.stream().map(m -> switch (m) { case MProperty q -> q.doc(); case MGetter g -> g.doc(); case MSetter s -> s.doc(); case MMethod f -> f.doc(); default -> null; }).filter(Objects::nonNull).findFirst().orElse(null);
    }
}
