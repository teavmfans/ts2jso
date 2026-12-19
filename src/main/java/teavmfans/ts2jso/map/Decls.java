package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.lower.*;
import teavmfans.ts2jso.model.*;
import teavmfans.ts2jso.patch.Rules;
import teavmfans.ts2jso.scope.*;

/** Every Java file to be written, found by symbol or by name. A type is registered as soon as something refers to it; its members follow later. */
final class Decls {
    final Lowering x;
    final Rules rules;
    final Map<String, JDecl> byName = new LinkedHashMap<>();
    final Map<String, JDecl> bySymbol = new HashMap<>();
    final Map<String, String> shapes = new HashMap<>();
    final Set<String> taken = new HashSet<>();
    final Map<String, Runnable> pending = new LinkedHashMap<>();
    final TypeMap types;
    final DeclMap declMap;
    /** The callback types each library passes to JavaScript, by its Java package. */
    final Map<String, SortedSet<String>> passedFunctors = new HashMap<>();
    /** The library whose declarations are being made now. */
    Library current;

    Decls(Lowering x, Rules rules, DeclMap declMap) {
        this.x = x;
        this.rules = rules;
        this.declMap = declMap;
        this.types = new TypeMap(x, this);
    }

    /** The type a patch gives a declaration instead of its own, written in TypeScript. */
    TsType override(String id, TsType own) {
        var text = rules.type(id);
        if (text == null) return own;
        var t = x.program().parse(text, id);
        if (t == null) throw new IllegalArgumentException("patch: not a TypeScript type for " + id + ": " + text);
        return t;
    }

    /** Notes that a library needs a conversion from this callback type to a JavaScript function. */
    void converted(JType functor, String pkg) { passedFunctors.computeIfAbsent(library(home(pkg)).root(), _ -> new TreeSet<>()).add(functor.name()); }

    String home(String pkg) { return isHere(pkg) ? pkg : current.root(); }

    /** The library a Java package belongs to. */
    Library library(String pkg) {
        return x.program().libraries().stream().filter(l -> pkg.equals(l.root()) || pkg.startsWith(l.root() + ".")).max(Comparator.comparingInt(l -> l.root().length())).orElseThrow();
    }

    boolean isHere(String pkg) { return library(pkg).binding().equals(current.binding()); }

    /** Nothing new can be added to a library that has a binding of its own; what a place in it would need goes to the library being made. */
    Place home(Place p) { return isHere(p.pkg()) ? p : p.named(current.root(), p.path()); }

    boolean isTaken(String pkg, String name) { return taken.contains((pkg + "." + name).toLowerCase()); }

    String free(String pkg, String name) {
        var n = name;
        for (var i = 2; isTaken(pkg, n); i++) n = name + i;
        return n;
    }

    JDecl register(JDecl d, Symbol s) {
        if (!isHere(d.pkg())) throw new IllegalStateException(d.fullName() + " is needed, and the binding of " + library(d.pkg()).npm() + " does not have it");
        d.name(free(d.pkg(), d.name()));
        taken.add(d.fullName().toLowerCase());
        byName.put(d.fullName(), d);
        if (s != null) bySymbol.put(s.id(), d);
        return d;
    }

    JDecl get(JType t) { return t == null ? null : byName.get(t.name()); }
    boolean isFunctor(JType t) { var d = get(t); return d != null && d.kind() == DeclKind.FUNCTOR; }
    /** A callback type whose lambdas need a wrapper, so that what JavaScript leaves out arrives as null. */
    boolean fillsMissing(JType t) {
        if (!isFunctor(t)) return false;
        fill(get(t));
        return get(t).fillsUpTo() != null;
    }
    int depth(JDecl d) { var up = get(d.superClass()); return up == null ? 0 : 1 + depth(up); }

    JDecl of(Symbol s) {
        var known = bySymbol.get(s.id());
        if (known != null) return known;
        var name = rules.javaName(s.id(), s.id());
        var d = new JDecl().id(s.id()).pkg(Names.pkg(s.scope())).name(name != null ? name : Names.type(s.scope().shownName(s.name())));
        var kept = x.kept(s);
        if (!kept.isEmpty()) rules.markKept(s.id());
        d.typeVars(kept.stream().map(p -> Names.variable(p.name())).toList());
        d.kind(switch (x.kind(s)) { case CLASS -> DeclKind.CLASS; case FUNCTOR -> DeclKind.FUNCTOR; case LITERALS, ENUM -> DeclKind.CONSTANTS; default -> DeclKind.INTERFACE; });
        register(d, s);
        var vars = new LinkedHashMap<String, String>();
        kept.forEach(p -> vars.put(p.name(), Names.variable(p.name())));
        declMap.declare(d, s, new Place(d.pkg(), d.name(), vars, d.type()));
        return d;
    }

    JType functor(TFunction f, Place p) {
        var made = new JMethod[1];
        var notes = x.collecting(() -> made[0] = declMap.callbackMethod(f, p));
        var m = made[0];
        var vars = p.vars().values().stream().filter(v -> Stream.concat(Stream.of(m.returns()), m.params().stream().map(JParam::type)).anyMatch(t -> Methods.mentions(t, v))).distinct().toList();
        var name = p.path();
        for (var i = 2; isTaken(p.pkg(), name) && !sameCallback(byName.get(p.pkg() + "." + name), m, vars); i++) name = p.path() + i;
        var d = byName.get(p.pkg() + "." + name);
        if (d == null) {
            if (home(p) != p) return functor(f, home(p));
            d = register(new JDecl().id(localId(p.pkg(), name)).pkg(p.pkg()).name(name).kind(DeclKind.FUNCTOR).typeVars(vars), null);
            declMap.callback(d, f, m, notes);
        }
        return d.type();
    }

    static boolean sameCallback(JDecl d, JMethod m, List<String> vars) {
        return d != null && d.kind() == DeclKind.FUNCTOR && d.typeVars().equals(vars) && !d.methods().isEmpty() && d.methods().getFirst().key().equals(m.key()) && d.methods().getFirst().returns().equals(m.returns());
    }

    String localId(String pkg, String name) {
        var lib = library(pkg);
        return lib.prefix() + (pkg.equals(lib.root()) ? name : pkg.substring(lib.root().length() + 1) + "." + name);
    }

    /** A nameless object type: an interface called after the place it stands in. */
    JType anonymous(TsType t, Place p) {
        var text = Ts.text(t);
        var vars = new LinkedHashMap<String, String>();
        Subst.free(t).forEach(v -> { if (p.vars().containsKey(v)) vars.put(v, p.vars().get(v)); });
        var name = p.path();
        for (var i = 2; isTaken(p.pkg(), name) && !text.equals(shapes.get(p.pkg() + "." + name)); i++) name = p.path() + i;
        var d = byName.get(p.pkg() + "." + name);
        if (d == null) {
            if (home(p) != p) return anonymous(t, home(p));
            d = new JDecl().id(localId(p.pkg(), name)).pkg(p.pkg()).name(name).kind(DeclKind.INTERFACE).typeVars(List.copyOf(vars.values()));
            shapes.put(d.fullName(), text);
            register(d, null);
            declMap.declare(d, t, new Place(p.pkg(), name, vars, d.type()));
        }
        return d.type();
    }

    JType enumType(Symbol s) {
        var d = of(s);
        return d.constantType();
    }

    /** Fills in the members of a type now, its parents' first; needed before anything is compared with them. */
    void fill(JDecl d) {
        var job = pending.remove(d.fullName());
        if (job != null) job.run();
    }

    void fillAll() { while (!pending.isEmpty()) fill(byName.get(pending.keySet().iterator().next())); }
}
