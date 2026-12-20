package teavmfans.ts2jso.scope;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.lower.AstMap;

/** The names inside declarations that a {@link Qualifier} went through. */
final class References {
    final Program program;

    References(Program program) { this.program = program; }

    /** What a declaration at the top of some file needs, itself left out. */
    Set<Symbol> of(Symbol s) {
        var out = new LinkedHashSet<Symbol>();
        names(s, n -> { var o = top(n); if (o != null && o != s) out.add(o); });
        return out;
    }

    /** The declaration at the top of a file that an id is in; null for what is in none of the files. */
    Symbol top(String id) {
        var at = id.indexOf('#');
        var dot = id.indexOf('.', at);
        return at < 0 ? null : program.symbol(dot < 0 ? id : id.substring(0, dot));
    }

    static void names(Symbol s, Consumer<String> f) {
        s.decls.stream().filter(d -> !(d instanceof DNamespace)).forEach(d -> AstMap.decl(d, t -> names(t, f)));
        if (s.inner != null) s.inner.symbols.values().forEach(i -> names(i, f));
    }

    static TsType names(TsType t, Consumer<String> f) {
        if (t instanceof TRef r) f.accept(r.name());
        if (t instanceof TQuery q) f.accept(q.name());
        return AstMap.children(t, x -> names(x, f));
    }
}
