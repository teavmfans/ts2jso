package teavmfans.ts2jso.scope;

import module java.base;
import teavmfans.ts2jso.ast.*;

/** Everything declared under one name in one scope: TypeScript merges them. */
public final class Symbol {
    final Scope scope;
    final String name, id;
    final List<TsDecl> decls = new ArrayList<>();
    Scope inner;

    Symbol(Scope scope, String name, String id) {
        this.scope = scope;
        this.name = name;
        this.id = id;
    }

    public Scope scope() { return scope; }
    public String name() { return name; }
    public String id() { return id; }
    public List<TsDecl> decls() { return decls; }
    public Scope inner() { return inner; }

    public <T extends TsDecl> List<T> all(Class<T> kind) { return decls.stream().filter(kind::isInstance).map(kind::cast).toList(); }
    public <T extends TsDecl> T first(Class<T> kind) { return all(kind).stream().findFirst().orElse(null); }
    public boolean has(Class<? extends TsDecl> kind) { return decls.stream().anyMatch(kind::isInstance); }

    @Override public String toString() { return id; }
}
