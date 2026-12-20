package teavmfans.ts2jso.scope;

import module java.base;

/** A library's global scope, a module or a namespace. {@code module} and {@code jsPath} say where its values live at run time, {@code root} in which Java package. */
public final class Scope {
    /** @param name null for {@code import * as local} */
    record Import(String module, String name, boolean typeOnly) {}

    final Program program;
    final Scope parent;
    final String root, path;
    final Map<String, Symbol> symbols = new LinkedHashMap<>();
    final Map<String, Import> imports = new LinkedHashMap<>();
    final Exports exports = new Exports();
    String module, jsPath, exportAssign;

    Scope(Program program, Scope parent, String root, String path, String module, String jsPath) {
        this.program = program;
        this.parent = parent;
        this.root = root;
        this.path = path;
        this.module = module;
        this.jsPath = jsPath;
    }

    public String path() { return path; }
    public String root() { return root; }
    public Scope outer() { return parent; }
    public String module() { return module; }
    public String jsPath() { return jsPath; }
    public Collection<Symbol> symbols() { return symbols.values(); }
    public boolean isGlobal() { return parent == null; }
    /** The module a package is itself. */
    public boolean isMain() { return path.endsWith("#"); }
    public boolean isModule() { return path.endsWith("/") || isMain(); }
    public String exportName(String local) { return exports.nameOf(local); }

    /** The name to call it by in Java: as it is exported, but not "default". */
    public String shownName(String local) { var out = exportName(local); return out.equals("default") ? local : out; }

    /** Whether a package's module hands out this value at run time, and does not only use it inside. */
    public boolean hasAtRuntime(String local) { return !isMain() || exports.isValue(local); }

    String childId(String name) { return path.isEmpty() ? name : isModule() ? path + name : path + "." + name; }

    Symbol symbol(String name) { return symbols.computeIfAbsent(name, n -> new Symbol(this, n, childId(n))); }

    Symbol resolve(String dotted) {
        var parts = dotted.split("\\.");
        for (var s = this; s != null; s = s.parent) {
            if (s.symbols.containsKey(parts[0])) { var found = inside(s.symbols.get(parts[0]), parts, 1); if (found != null) return found; }
            var from = s.imports.get(parts[0]);
            if (from != null) return from.name != null ? inside(program.exported(from.module, from.name), parts, 1) : parts.length < 2 ? null : inside(program.exported(from.module, parts[1]), parts, 2);
        }
        return program.global(dotted);
    }

    static Symbol inside(Symbol s, String[] parts, int from) {
        for (var i = from; s != null && i < parts.length; i++) s = s.inner == null ? null : s.inner.symbols.get(parts[i]);
        return s;
    }

    /** A name nothing here explains: as it is when it may belong to the browser or to TypeScript's own library, with its package when it was imported. */
    String unresolved(String dotted) {
        var first = dotted.split("\\.")[0];
        for (var s = this; s != null; s = s.parent) {
            var from = s.imports.get(first);
            if (from != null) return from.module + "#" + (from.name == null ? dotted.substring(Math.min(dotted.length(), first.length() + 1)) : from.name + dotted.substring(first.length()));
        }
        return dotted;
    }

    Symbol exported(String name, Set<Scope> seen) {
        if (!seen.add(this)) return null;
        if (exports.local.containsKey(name)) return resolve(exports.local.get(name));
        var from = exports.passedOn.get(name);
        if (from != null) return from.name() == null ? null : program.exported(from.module(), from.name(), seen);
        if (!exports.explicit && symbols.containsKey(name)) return symbols.get(name);
        return exports.stars.stream().map(m -> program.exported(m, name, seen)).filter(Objects::nonNull).findFirst().orElse(null);
    }
}
