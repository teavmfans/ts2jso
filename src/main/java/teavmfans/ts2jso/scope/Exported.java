package teavmfans.ts2jso.scope;

import module java.base;

/**
 * What a name that a module hands out stands for in the end, through every file that passes it on: a declaration, a module as a whole,
 * or {@code name} in a package that was not read.
 */
record Exported(Symbol symbol, Scope whole, String module, String name, boolean typeOnly) {
    static Exported of(Scope s, String name) { return of(s, name, false, new HashSet<>()); }

    static Exported of(Scope s, String name, boolean typeOnly, Set<String> seen) {
        if (!seen.add(s.path + name)) return null;
        var x = s.exports;
        var local = x.local.get(name);
        if (local != null) {
            var t = typeOnly || x.typesOnly.contains(local);
            var i = s.symbols.containsKey(local) ? null : s.imports.get(local);
            return i == null ? symbol(s.resolve(local), t) : from(s, i.module(), i.name(), t || i.typeOnly(), seen);
        }
        var p = x.passedOn.get(name);
        if (p != null) return from(s, p.module(), p.name(), typeOnly || p.typeOnly(), seen);
        if (!x.explicit && s.symbols.containsKey(name)) return symbol(s.symbols.get(name), typeOnly);
        return x.stars.stream().map(s.program.modules::get).filter(Objects::nonNull).map(m -> of(m, name, typeOnly, seen)).filter(Objects::nonNull).findFirst().orElse(null);
    }

    static Exported from(Scope s, String module, String name, boolean typeOnly, Set<String> seen) {
        var m = s.program.modules.get(module);
        return m == null ? new Exported(null, null, module, name, typeOnly) : name == null ? new Exported(null, m, null, null, typeOnly) : of(m, name, typeOnly, seen);
    }

    static Exported symbol(Symbol s, boolean typeOnly) { return s == null ? null : new Exported(s, null, null, null, typeOnly); }

    /** Every name a module hands out, its own and what it passes on from the modules that were read, and into {@code unread} the others it passes on whole. */
    static SequencedSet<String> names(Scope s, Set<Scope> seen, Set<String> unread) {
        var out = new LinkedHashSet<String>();
        if (!seen.add(s)) return out;
        var x = s.exports;
        out.addAll(x.local.keySet());
        out.addAll(x.passedOn.keySet());
        if (!x.explicit) out.addAll(s.symbols.keySet());
        for (var star : x.stars) {
            var m = s.program.modules.get(star);
            if (m == null) unread.add(star); else names(m, seen, unread).stream().filter(n -> !n.equals("default")).forEach(out::add);
        }
        return out;
    }
}
