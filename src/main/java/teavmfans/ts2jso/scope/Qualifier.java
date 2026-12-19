package teavmfans.ts2jso.scope;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.lower.AstMap;

/** Rewrites the names inside one scope's declarations: to symbol ids, and type variables to "%Name". */
final class Qualifier {
    final Scope scope;

    Qualifier(Scope scope) { this.scope = scope; }

    void run() { scope.symbols.values().forEach(s -> s.decls.replaceAll(this::decl)); }

    TsDecl decl(TsDecl d) {
        return switch (d) {
            case DInterface i -> {
                var vars = vars(Set.of(), i.typeParams());
                yield new DInterface(i.doc(), i.mods(), i.line(), i.name(), params(i.typeParams(), vars), i.heritage().stream().map(t -> type(t, vars)).toList(), members(i.members(), vars));
            }
            case DClass k -> {
                var vars = vars(Set.of(), k.typeParams());
                yield new DClass(k.doc(), k.mods(), k.line(), k.name(), params(k.typeParams(), vars), type(k.superClass(), vars),
                        k.implementsTypes().stream().map(t -> type(t, vars)).toList(), members(k.members(), vars));
            }
            case DTypeAlias a -> {
                var vars = vars(Set.of(), a.typeParams());
                yield new DTypeAlias(a.doc(), a.mods(), a.line(), a.name(), params(a.typeParams(), vars), type(a.type(), vars));
            }
            case DFunction f -> new DFunction(f.doc(), f.mods(), f.line(), f.name(), (TFunction) type(f.sig(), Set.of()));
            case DVar v -> new DVar(v.doc(), v.mods(), v.line(), v.name(), v.kind(), type(v.type(), Set.of()), v.init());
            default -> d;
        };
    }

    List<TypeParam> params(List<TypeParam> ps, Set<String> vars) { return AstMap.typeParams(ps, t -> type(t, vars)); }
    List<TsMember> members(List<TsMember> ms, Set<String> vars) { return ms.stream().map(m -> AstMap.member(m, t -> type(t, vars))).toList(); }

    TsType type(TsType t, Set<String> vars) {
        return switch (t) {
            case null -> null;
            case TRef r -> new TRef(name(r.name(), vars), r.args().stream().map(a -> type(a, vars)).toList());
            case TQuery q -> new TQuery(name(q.name(), Set.of()), q.args().stream().map(a -> type(a, vars)).toList());
            case TFunction f -> { var in = vars(vars, f.typeParams()); yield AstMap.children(f, x -> type(x, in)); }
            case TMapped m -> { var in = with(vars, Set.of(m.key())); yield AstMap.children(m, x -> type(x, in)); }
            case TConditional c -> {
                var in = with(vars, infers(c.extendsType()));
                yield new TConditional(type(c.check(), vars), type(c.extendsType(), in), type(c.then(), in), type(c.otherwise(), vars));
            }
            default -> AstMap.children(t, x -> type(x, vars));
        };
    }

    String name(String name, Set<String> vars) {
        if (vars.contains(name)) return "%" + name;
        var s = scope.resolve(name);
        if (s != null) return s.id;
        var bare = name.replaceFirst("^(window|globalThis|self)\\.", "");
        if (bare.equals(name)) return scope.unresolved(name);
        s = scope.program.global(bare);
        return s == null ? bare : s.id;
    }

    static Set<String> vars(Set<String> outer, List<TypeParam> ps) { return with(outer, ps.stream().map(TypeParam::name).toList()); }

    static Set<String> with(Set<String> outer, Collection<String> more) {
        if (more.isEmpty()) return outer;
        var out = new HashSet<>(outer);
        out.addAll(more);
        return out;
    }

    static Set<String> infers(TsType t) {
        var out = new HashSet<String>();
        collectInfers(t, out);
        return out;
    }

    static void collectInfers(TsType t, Set<String> out) {
        if (t instanceof TInfer i) out.add(i.name());
        AstMap.children(t, x -> { collectInfers(x, out); return x; });
    }
}
