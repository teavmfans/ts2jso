package teavmfans.ts2jso.scope;

import module java.base;
import teavmfans.ts2jso.ast.*;

/** All declarations of a library by scope, every type reference rewritten to the full id of what it names. */
public final class Program {
    final Scope global = new Scope(null, "", null, "");
    final Map<String, Scope> modules = new LinkedHashMap<>();
    final Map<String, Symbol> byId = new LinkedHashMap<>();

    public static Program of(List<TsDecl> decls) {
        var p = new Program();
        p.collect(p.global, decls);
        p.modules.values().forEach(p::linkModule);
        p.scopes().forEach(s -> s.symbols.values().forEach(sym -> p.byId.put(sym.id, sym)));
        p.scopes().forEach(s -> new Qualifier(s).run());
        return p;
    }

    public Scope global() { return global; }

    /** A type written outside the library, its names looked up in the global scope; null when it is not a type. */
    public TsType parse(String text) {
        var t = teavmfans.ts2jso.parse.DtsParser.parseType(text);
        return t == null ? null : new Qualifier(global).type(t, Set.of());
    }

    public Symbol symbol(String id) { return byId.get(id); }

    public List<Scope> scopes() {
        var out = new ArrayList<Scope>();
        addScopes(global, out);
        modules.values().forEach(m -> addScopes(m, out));
        return out;
    }

    void addScopes(Scope s, List<Scope> out) {
        out.add(s);
        s.symbols.values().forEach(sym -> { if (sym.inner != null) addScopes(sym.inner, out); });
    }

    void collect(Scope scope, List<TsDecl> decls) {
        for (var d : decls) switch (d) {
            case DGlobal g -> collect(global, g.body());
            case DModule m -> { if (m.body() != null) collect(module(m.name()), m.body()); }
            case DNamespace n -> collect(namespace(scope, n), n.body());
            case DExport e -> e.specs().forEach(s -> { if (e.from() == null && s.alias() != null) scope.exportNames.put(s.name(), s.alias()); });
            case DExportAssign a -> scope.exportAssign = a.name();
            case DInterface i -> scope.symbol(i.name()).decls.add(i);
            case DClass k -> { if (k.name() != null) scope.symbol(k.name()).decls.add(k); }
            case DTypeAlias a -> scope.symbol(a.name()).decls.add(a);
            case DFunction f -> { if (f.name() != null) scope.symbol(f.name()).decls.add(f); }
            case DVar v -> scope.symbol(v.name()).decls.add(v);
            case DEnum e -> scope.symbol(e.name()).decls.add(e);
            case DImport _, DImportEquals _, DExportStar _, DExportAsNamespace _ -> {}
        }
    }

    Scope module(String name) { return modules.computeIfAbsent(name, n -> new Scope(global, n + "/", n, "")); }

    Scope namespace(Scope scope, DNamespace n) {
        for (var part : n.name().split("\\.")) {
            var sym = scope.symbol(part);
            if (sym.inner == null) sym.inner = new Scope(scope, sym.id, scope.module, scope.jsPath + part + ".");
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
