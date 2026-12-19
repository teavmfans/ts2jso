package teavmfans.ts2jso.lower;

import module java.base;
import teavmfans.ts2jso.ast.*;

/** Rebuilds a syntax node with a function applied to each type directly inside it. */
public final class AstMap {
    private AstMap() {}

    public static TsType children(TsType t, UnaryOperator<TsType> f) {
        return switch (t) {
            case null -> null;
            case TKeyword _, TLiteral _ -> t;
            case TTemplate x -> new TTemplate(x.texts(), all(x.types(), f));
            case TRef x -> new TRef(x.name(), all(x.args(), f));
            case TQuery x -> new TQuery(x.name(), all(x.args(), f));
            case TImportType x -> new TImportType(x.typeof(), x.module(), x.qualifier(), all(x.args(), f));
            case TUnion x -> new TUnion(all(x.types(), f));
            case TIntersection x -> new TIntersection(all(x.types(), f));
            case TArray x -> new TArray(one(x.element(), f));
            case TTuple x -> new TTuple(x.elements().stream().map(e -> new TupleElem(e.name(), one(e.type(), f), e.optional(), e.rest())).toList());
            case TObject x -> new TObject(x.members().stream().map(m -> member(m, f)).toList());
            case TMapped x -> new TMapped(x.key(), one(x.in(), f), one(x.as(), f), one(x.value(), f), x.readonlyMod(), x.optionalMod());
            case TFunction x -> function(x, f);
            case TConditional x -> new TConditional(one(x.check(), f), one(x.extendsType(), f), one(x.then(), f), one(x.otherwise(), f));
            case TInfer x -> new TInfer(x.name(), one(x.constraint(), f));
            case TOperator x -> new TOperator(x.op(), one(x.type(), f));
            case TIndexed x -> new TIndexed(one(x.object(), f), one(x.index(), f));
            case TPredicate x -> new TPredicate(x.param(), one(x.type(), f), x.asserts());
        };
    }

    public static TFunction function(TFunction x, UnaryOperator<TsType> f) {
        return new TFunction(typeParams(x.typeParams(), f), params(x.params(), f), one(x.returns(), f), x.construct(), x.isAbstract());
    }

    public static TsMember member(TsMember m, UnaryOperator<TsType> f) {
        return switch (m) {
            case MProperty p -> new MProperty(p.doc(), p.mods(), p.name(), p.nameKind(), p.optional(), one(p.type(), f));
            case MMethod x -> new MMethod(x.doc(), x.mods(), x.name(), x.nameKind(), x.optional(), (TFunction) f.apply(x.sig()));
            case MCall c -> new MCall(c.doc(), (TFunction) f.apply(c.sig()));
            case MConstruct c -> new MConstruct(c.doc(), (TFunction) f.apply(c.sig()));
            case MIndex i -> new MIndex(i.doc(), i.mods(), params(i.params(), f), one(i.type(), f));
            case MGetter g -> new MGetter(g.doc(), g.mods(), g.name(), g.nameKind(), one(g.type(), f));
            case MSetter s -> new MSetter(s.doc(), s.mods(), s.name(), s.nameKind(), s.param() == null ? null : param(s.param(), f));
            case MConstructor c -> new MConstructor(c.doc(), c.mods(), params(c.params(), f));
        };
    }

    public static List<TypeParam> typeParams(List<TypeParam> ps, UnaryOperator<TsType> f) {
        return ps.stream().map(p -> new TypeParam(p.mods(), p.name(), one(p.constraint(), f), one(p.defaultType(), f))).toList();
    }

    static List<Param> params(List<Param> ps, UnaryOperator<TsType> f) { return ps.stream().map(p -> param(p, f)).toList(); }
    static Param param(Param p, UnaryOperator<TsType> f) { return new Param(p.mods(), p.name(), one(p.type(), f), p.optional(), p.rest()); }
    static List<TsType> all(List<TsType> ts, UnaryOperator<TsType> f) { return ts.stream().map(f).toList(); }
    static TsType one(TsType t, UnaryOperator<TsType> f) { return t == null ? null : f.apply(t); }
}
