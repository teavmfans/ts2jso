package teavmfans.ts2jso.scope;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.ast.Modifier;
import teavmfans.ts2jso.lower.AstMap;

/** One name for each declaration that stays, and the declarations written with these names. A name two files use for different things gets a number: {@code Text$1}. */
final class Renames {
    final Program program;
    final References references;
    final Map<Symbol, String> names = new HashMap<>();
    final Map<String, String> namespaces = new HashMap<>();
    final Set<String> taken = new HashSet<>();
    /** Local name of what comes from another package, by its id. */
    final Map<String, String> foreign = new TreeMap<>();

    Renames(Program program, Map<Symbol, String> kept, List<Scope> additions) {
        this.program = program;
        this.references = new References(program);
        var outside = new TreeSet<String>();
        Stream.concat(kept.keySet().stream(), additions.stream().flatMap(a -> a.symbols.values().stream())).forEach(s -> {
            var vars = new HashSet<String>();
            var used = new HashSet<Symbol>();
            References.names(s, n -> {
                if (n.startsWith("%")) vars.add(n.substring(1));
                else if (n.indexOf('#') < 0) taken.add(first(n));
                else if (references.top(n) != null) used.add(references.top(n));
                else outside.add(first(n));
            });
            used.stream().map(Symbol::name).filter(vars::contains).forEach(taken::add);
        });
        kept.values().stream().filter(ns -> !ns.isEmpty()).distinct().forEach(ns -> namespaces.put(ns, free(ns)));
        kept.forEach((s, ns) -> names.put(s, ns.isEmpty() ? free(s.name) : namespace(ns) + "." + s.name));
        outside.forEach(id -> foreign.put(id, free(id.substring(id.indexOf('#') + 1))));
    }

    /** An id or a name without what comes after the first dot of the name. */
    static String first(String id) {
        var dot = id.indexOf('.', Math.max(0, id.indexOf('#')));
        return dot < 0 ? id : id.substring(0, dot);
    }

    String free(String name) { return IntStream.iterate(0, i -> i + 1).mapToObj(i -> i == 0 ? name : name + "$" + i).filter(taken::add).findFirst().orElseThrow(); }

    String of(Symbol s) { return names.get(s); }
    String namespace(String exported) { return namespaces.get(exported); }

    List<TsDecl> imports() {
        return foreign.entrySet().stream().map(e -> {
            var at = e.getKey().indexOf('#');
            return (TsDecl) new DImport("", Set.of(), 0, null, false, null, List.of(new ImportSpec(e.getKey().substring(at + 1), e.getValue(), false)), e.getKey().substring(0, at));
        }).toList();
    }

    List<TsDecl> all(Scope s) { return s.symbols.values().stream().flatMap(x -> decls(x, x.name).stream()).toList(); }

    List<TsDecl> decls(Symbol s) { return decls(s, of(s).substring(of(s).lastIndexOf('.') + 1)); }

    List<TsDecl> decls(Symbol s, String name) {
        var out = new ArrayList<TsDecl>();
        for (var d : s.decls) if (!(d instanceof DNamespace)) out.add(named(AstMap.decl(d, this::type), name));
        var ns = s.first(DNamespace.class);
        if (ns != null) out.add(new DNamespace(ns.doc(), mods(ns), ns.line(), name, all(s.inner)));
        return out;
    }

    static Set<Modifier> mods(TsDecl d) { return d.mods().stream().filter(m -> m != Modifier.EXPORT && m != Modifier.DEFAULT).collect(Collectors.toCollection(() -> EnumSet.noneOf(Modifier.class))); }

    static TsDecl named(TsDecl d, String name) {
        return switch (d) {
            case DInterface i -> new DInterface(i.doc(), mods(i), i.line(), name, i.typeParams(), i.heritage(), i.members());
            case DClass k -> new DClass(k.doc(), mods(k), k.line(), name, k.typeParams(), k.superClass(), k.implementsTypes(), k.members());
            case DTypeAlias a -> new DTypeAlias(a.doc(), mods(a), a.line(), name, a.typeParams(), a.type());
            case DFunction f -> new DFunction(f.doc(), mods(f), f.line(), name, f.sig());
            case DVar v -> new DVar(v.doc(), mods(v), v.line(), name, v.kind(), v.type(), v.init());
            case DEnum e -> new DEnum(e.doc(), mods(e), e.line(), name, e.members());
            default -> d;
        };
    }

    TsType type(TsType t) {
        return switch (AstMap.children(t, this::type)) {
            case TRef r -> new TRef(name(r.name()), r.args());
            case TQuery q -> new TQuery(name(q.name()), q.args());
            case null -> null;
            case TsType other -> other;
        };
    }

    String name(String id) {
        if (id.startsWith("%")) return id.substring(1);
        if (id.indexOf('#') < 0) return id.substring(id.lastIndexOf('/') + 1);
        var top = references.top(id);
        return (top == null ? foreign.get(first(id)) : of(top)) + id.substring(first(id).length());
    }
}
