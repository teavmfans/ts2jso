package teavmfans.ts2jso.scope;

import module java.base;

/** The global scope, a namespace or a module. {@code module} and {@code jsPath} say where its values live at run time. */
public final class Scope {
    final Scope parent;
    final String path;
    final Map<String, Symbol> symbols = new LinkedHashMap<>();
    final Map<String, String> exportNames = new LinkedHashMap<>();
    String module, jsPath, exportAssign;

    Scope(Scope parent, String path, String module, String jsPath) {
        this.parent = parent;
        this.path = path;
        this.module = module;
        this.jsPath = jsPath;
    }

    public String path() { return path; }
    public Scope outer() { return parent; }
    public String module() { return module; }
    public String jsPath() { return jsPath; }
    public Collection<Symbol> symbols() { return symbols.values(); }
    public boolean isGlobal() { return parent == null && path.isEmpty(); }
    public boolean isModule() { return path.endsWith("/"); }
    public String exportName(String local) { return exportNames.getOrDefault(local, local); }

    String childId(String name) { return path.isEmpty() ? name : isModule() ? path + name : path + "." + name; }

    Symbol symbol(String name) { return symbols.computeIfAbsent(name, n -> new Symbol(this, n, childId(n))); }

    Symbol resolve(String dotted) {
        var parts = dotted.split("\\.");
        for (var s = this; s != null; s = s.parent) {
            var found = s.symbols.get(parts[0]);
            for (var i = 1; found != null && i < parts.length; i++) found = found.inner == null ? null : found.inner.symbols.get(parts[i]);
            if (found != null) return found;
        }
        return null;
    }
}
