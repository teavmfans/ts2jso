package teavmfans.ts2jso.scope;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.lower.LibTypes;

/** All declarations of one or more libraries by scope, every type reference rewritten to the full id of what it names. */
public final class Program {
    /** One library's scopes: what it adds to the global scope, and the module it is itself, null when it is none. */
    record Unit(Library library, Scope global, Scope main) {}

    final List<Library> libraries;
    final List<Unit> units = new ArrayList<>();
    final Map<String, Scope> modules = new LinkedHashMap<>();
    final Map<String, Symbol> byId = new LinkedHashMap<>();

    Program(List<Library> libraries) { this.libraries = libraries; }

    public static Program of(List<Library> libraries) {
        var p = new Program(libraries);
        libraries.forEach(p::add);
        p.modules.values().forEach(p::linkModule);
        p.scopes().forEach(s -> s.symbols.values().forEach(sym -> p.byId.putIfAbsent(sym.id, sym)));
        p.scopes().forEach(s -> new Qualifier(s).run());
        return p;
    }

    void add(Library lib) {
        var global = new Scope(this, null, lib.root(), "", null, "");
        var main = lib.isModule() ? new Scope(this, global, lib.root(), lib.prefix(), lib.npm(), "") : null;
        var u = new Unit(lib, global, main);
        units.add(u);
        if (main != null) modules.put(lib.npm(), main);
        collect(u, main == null ? global : main, lib.decls());
    }

    /** A type written outside the library, its names looked up where the declaration with this id stands; null when it is not a type. */
    public TsType parse(String text, String id) {
        var t = teavmfans.ts2jso.parse.DtsParser.parseType(text);
        var home = units.stream().map(Unit::main).filter(m -> m != null && id.startsWith(m.path())).findFirst().orElse(units.getLast().global);
        return t == null ? null : new Qualifier(home).type(t, Set.of());
    }

    public List<Library> libraries() { return libraries; }
    public Symbol symbol(String id) { return byId.get(id); }
    Symbol exported(String module, String name) { return exported(module, name, new HashSet<>()); }
    Symbol exported(String module, String name, Set<Scope> seen) { var m = modules.get(module); return m == null ? null : m.exported(name, seen); }

    Symbol global(String dotted) {
        var parts = dotted.split("\\.");
        return units.stream().map(u -> Scope.inside(u.global.symbols.get(parts[0]), parts, 1)).filter(Objects::nonNull).findFirst().orElse(null);
    }

    public List<Scope> scopes() { return units.stream().flatMap(u -> scopes(u.library).stream()).toList(); }

    public List<Scope> scopes(Library lib) {
        var out = new ArrayList<Scope>();
        for (var u : units) if (u.library == lib) {
            addScopes(u.global, out);
            modules.values().stream().filter(m -> m.parent == u.global).forEach(m -> addScopes(m, out));
        }
        return out;
    }

    void addScopes(Scope s, List<Scope> out) {
        out.add(s);
        s.symbols.values().forEach(sym -> { if (sym.inner != null) addScopes(sym.inner, out); });
    }

    void collect(Unit u, Scope scope, List<TsDecl> decls) {
        for (var d : decls) {
            if (scope.isModule()) scope.exports.see(d);
            switch (d) {
                case DGlobal g -> collect(u, u.global, g.body().stream().filter(x -> !addsToLibraryType(x)).toList());
                case DModule m -> { if (m.body() != null) collect(u, module(u, m.name()), m.body()); }
                case DNamespace n -> collect(u, namespace(scope, n), n.body());
                case DExportAssign a -> { if (!a.isDefault()) scope.exportAssign = a.name(); }
                case DInterface i -> scope.symbol(i.name()).decls.add(i);
                case DClass k -> { if (k.name() != null) scope.symbol(k.name()).decls.add(k); }
                case DTypeAlias a -> scope.symbol(a.name()).decls.add(a);
                case DFunction f -> { if (f.name() != null) scope.symbol(f.name()).decls.add(f); }
                case DVar v -> scope.symbol(v.name()).decls.add(v);
                case DEnum e -> scope.symbol(e.name()).decls.add(e);
                case DImport i -> {
                    if (i.name() != null) scope.imports.put(i.name(), new Scope.Import(i.module(), "default", i.typeOnly()));
                    if (i.namespaceName() != null) scope.imports.put(i.namespaceName(), new Scope.Import(i.module(), null, i.typeOnly()));
                    i.named().forEach(s -> scope.imports.put(s.alias() == null ? s.name() : s.alias(), new Scope.Import(i.module(), s.name(), i.typeOnly() || s.typeOnly())));
                }
                case DExport _, DImportEquals _, DExportStar _, DExportAsNamespace _ -> {}
            }
        }
    }

    /** {@code declare global { interface Node {} }} names a type that has a Java class already; it does not make a new one. */
    static boolean addsToLibraryType(TsDecl d) { return d instanceof DInterface i && LibTypes.get(i.name()) != null; }

    Scope module(Unit u, String name) { return modules.computeIfAbsent(name, n -> new Scope(this, u.global, u.library.root(), n + "/", n, "")); }

    Scope namespace(Scope scope, DNamespace n) {
        for (var part : n.name().split("\\.")) {
            var sym = scope.symbol(part);
            if (sym.inner == null) sym.inner = new Scope(this, scope, scope.root, sym.id, scope.module, scope.jsPath + part + ".");
            if (!sym.decls.contains(n)) sym.decls.add(n);
            scope = sym.inner;
        }
        return scope;
    }

    /** {@code declare module "m" { export = Ns }}: the values of Ns are the exports of m, not members of a global Ns. */
    void linkModule(Scope m) {
        var target = m.exportAssign == null ? null : m.resolve(m.exportAssign);
        if (target != null && target.inner != null) relocate(target.inner, m.module, "");
    }

    void relocate(Scope s, String module, String jsPath) {
        s.module = module;
        s.jsPath = jsPath;
        s.symbols.values().forEach(sym -> { if (sym.inner != null) relocate(sym.inner, module, jsPath + sym.name + "."); });
    }
}
