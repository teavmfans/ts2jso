package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.lower.*;
import teavmfans.ts2jso.scope.Symbol;

/** The pieces of one Java type, gathered from every TypeScript declaration that adds to it. */
final class Parts {
    final List<TsType> parents = new ArrayList<>();
    final List<TsMember> instance = new ArrayList<>(), statics = new ArrayList<>();
    final List<MConstruct> constructors = new ArrayList<>();
    boolean isAbstract, declaredClass;
    /** The class has a constructor that only itself or its subclasses may call. */
    boolean hiddenConstructor;
    String doc;
    Integer line;

    static Parts of(Lowering x, Symbol s) {
        var out = new Parts();
        var with = x.replaced(s.id(), x.params(s));
        for (var d : s.decls()) switch (d) {
            case DInterface i -> { out.seen(i.doc(), i.line()); out.parents.addAll(subst(i.heritage(), with)); out.add(i.members(), with); }
            case DClass k -> out.addClass(k, with);
            case DTypeAlias a -> { out.seen(a.doc(), a.line()); out.addType(x, x.head(Subst.apply(a.type(), with))); }
            case DVar v when v.type() instanceof TObject o -> out.addVar(x, s, v, o);
            default -> {}
        }
        return out;
    }

    static Parts of(Lowering x, TsType nameless) {
        var out = new Parts();
        out.addType(x, nameless);
        return out;
    }

    static List<TsType> subst(List<TsType> ts, Map<String, TsType> with) { return ts.stream().map(t -> Subst.apply(t, with)).toList(); }

    void seen(String doc, int line) {
        if (this.doc == null) this.doc = doc;
        if (this.line == null) this.line = line;
    }

    void add(List<TsMember> ms, Map<String, TsType> with) { ms.forEach(m -> instance.add(Subst.apply(m, with))); }

    void addClass(DClass k, Map<String, TsType> with) {
        seen(k.doc(), k.line());
        declaredClass = true;
        isAbstract |= k.mods().contains(Modifier.ABSTRACT);
        if (k.superClass() != null) parents.addFirst(Subst.apply(k.superClass(), with));
        parents.addAll(subst(k.implementsTypes(), with));
        for (var m : k.members()) {
            var one = Subst.apply(m, with);
            if (one instanceof MConstructor c) {
                if (c.mods().contains(Modifier.PRIVATE) || c.mods().contains(Modifier.PROTECTED)) hiddenConstructor = true;
                else constructors.add(new MConstruct(c.doc(), new TFunction(List.of(), c.params(), null, true, false)));
            } else (mods(one).contains(Modifier.STATIC) ? statics : instance).add(one);
        }
    }

    void addVar(Lowering x, Symbol s, DVar v, TObject o) {
        seen(v.doc(), v.line());
        for (var m : o.members()) switch (m) {
            case MConstruct c -> {
                constructors.add(c);
                if (constructors.size() > 1 || x.symbol(c.sig().returns()) == s) continue;
                var made = x.head(c.sig().returns());
                if (made instanceof TObject t) instance.addAll(t.members());
                else if (made instanceof TRef r && x.symbol(r) != s) parents.add(made);
            }
            case MProperty p when p.name().equals("prototype") -> {}
            default -> { if (o.members().stream().anyMatch(MConstruct.class::isInstance)) statics.add(m); }
        }
    }

    void addType(Lowering x, TsType t) {
        switch (t) {
            case TObject o -> instance.addAll(o.members());
            case TIntersection i -> i.types().forEach(p -> addType(x, x.head(p)));
            case TRef _ -> parents.add(t);
            default -> x.note("intersection-part");
        }
    }

    static Set<Modifier> mods(TsMember m) {
        return switch (m) {
            case MProperty p -> p.mods();
            case MMethod x -> x.mods();
            case MGetter g -> g.mods();
            case MSetter s -> s.mods();
            case MIndex i -> i.mods();
            default -> Set.of();
        };
    }
}
