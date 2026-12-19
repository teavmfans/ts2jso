package teavmfans.ts2jso.print;

import module java.base;
import teavmfans.ts2jso.ast.*;

import static java.util.stream.Collectors.joining;

public final class TypePrinter {
    private TypePrinter() {}

    public static String print(TsType t) {
        return switch (t) {
            case null -> "any";
            case TKeyword k -> k.name();
            case TLiteral l -> l.kind() == LitKind.STRING ? quote(l.value()) : l.value();
            case TTemplate tt -> template(tt);
            case TRef r -> r.name() + args(r.args());
            case TQuery q -> "typeof " + q.name() + args(q.args());
            case TImportType i -> (i.typeof() ? "typeof " : "") + "import(" + quote(i.module()) + ")" + (i.qualifier() == null ? "" : "." + i.qualifier()) + args(i.args());
            case TUnion u -> u.types().stream().map(TypePrinter::operand).collect(joining(" | "));
            case TIntersection i -> i.types().stream().map(TypePrinter::operand).collect(joining(" & "));
            case TArray a -> postfixOperand(a.element()) + "[]";
            case TTuple tu -> "[" + tu.elements().stream().map(TypePrinter::tupleElem).collect(joining(", ")) + "]";
            case TObject o -> MemberPrinter.object(o.members());
            case TMapped m -> mapped(m);
            case TFunction f -> function(f);
            case TConditional c -> operand(c.check()) + " extends " + operand(c.extendsType()) + " ? " + print(c.then()) + " : " + print(c.otherwise());
            case TInfer i -> "infer " + i.name() + (i.constraint() == null ? "" : " extends " + operand(i.constraint()));
            case TOperator o -> o.op() + " " + postfixOperand(o.type());
            case TIndexed i -> postfixOperand(i.object()) + "[" + print(i.index()) + "]";
            case TPredicate p -> (p.asserts() ? "asserts " : "") + p.param() + (p.type() == null ? "" : " is " + print(p.type()));
        };
    }

    static String operand(TsType t) {
        return t instanceof TFunction || t instanceof TConditional || t instanceof TUnion || t instanceof TIntersection ? "(" + print(t) + ")" : print(t);
    }

    static String postfixOperand(TsType t) {
        return t instanceof TOperator || t instanceof TInfer ? "(" + print(t) + ")" : operand(t);
    }

    static String args(List<TsType> args) {
        return args.isEmpty() ? "" : "<" + args.stream().map(TypePrinter::print).collect(joining(", ")) + ">";
    }

    static String tupleElem(TupleElem e) {
        var head = (e.rest() ? "..." : "") + (e.name() == null ? "" : e.name() + (e.optional() ? "?" : "") + ": ");
        return head + print(e.type()) + (e.name() == null && e.optional() ? "?" : "");
    }

    static String template(TTemplate t) {
        var sb = new StringBuilder("`").append(t.texts().getFirst());
        for (var k = 0; k < t.types().size(); k++) sb.append("${").append(print(t.types().get(k))).append("}").append(t.texts().get(k + 1));
        return sb.append("`").toString();
    }

    static String mapped(TMapped m) {
        var ro = m.readonlyMod() == null ? "" : m.readonlyMod() + " ";
        var as = m.as() == null ? "" : " as " + print(m.as());
        var opt = m.optionalMod() == null ? "" : m.optionalMod();
        return "{ " + ro + "[" + m.key() + " in " + print(m.in()) + as + "]" + opt + ": " + print(m.value()) + " }";
    }

    public static String function(TFunction f) {
        var head = (f.isAbstract() ? "abstract " : "") + (f.construct() ? "new " : "");
        return head + typeParams(f.typeParams()) + params(f.params()) + " => " + print(f.returns());
    }

    public static String typeParams(List<TypeParam> tps) {
        if (tps.isEmpty()) return "";
        return "<" + tps.stream().map(p -> mods(p.mods()) + p.name()
                + (p.constraint() == null ? "" : " extends " + print(p.constraint()))
                + (p.defaultType() == null ? "" : " = " + print(p.defaultType()))).collect(joining(", ")) + ">";
    }

    public static String params(List<Param> ps) {
        return "(" + ps.stream().map(TypePrinter::param).collect(joining(", ")) + ")";
    }

    static String param(Param p) {
        return mods(p.mods()) + (p.rest() ? "..." : "") + p.name() + (p.optional() ? "?" : "") + (p.type() == null ? "" : ": " + print(p.type()));
    }

    static String mods(Set<Modifier> mods) {
        return mods.stream().map(m -> m.name().toLowerCase() + " ").collect(joining());
    }

    public static String quote(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\"";
    }
}
