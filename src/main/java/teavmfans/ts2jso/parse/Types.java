package teavmfans.ts2jso.parse;

import module java.base;
import teavmfans.ts2jso.ast.*;

import static teavmfans.ts2jso.lex.TokKind.*;

final class Types {
    static final Set<String> KEYWORDS = Set.of("any", "unknown", "never", "void", "undefined", "null", "string", "number",
            "boolean", "bigint", "symbol", "object", "intrinsic");

    final Ctx x;
    final Cursor c;
    boolean noCond;

    Types(Ctx x) {
        this.x = x;
        this.c = x.c;
    }

    TsType type() { return inContext(false); }

    TsType typeNoCond() { return inContext(true); }

    TsType inContext(boolean nc) {
        var saved = noCond;
        noCond = nc;
        try {
            return typeHere();
        } finally {
            noCond = saved;
        }
    }

    TsType typeHere() {
        if (isFunctionStart()) return function(false, false);
        if (c.is("new") || (c.is("abstract") && c.is(1, "new"))) {
            var abs = c.eat("abstract");
            c.expect("new");
            return function(true, abs);
        }
        var t = union();
        if (noCond || !c.is("extends") || c.nl()) return t;
        c.i++;
        var ext = typeNoCond();
        c.expect("?");
        var then = type();
        c.expect(":");
        return new TConditional(t, ext, then, type());
    }

    boolean isFunctionStart() {
        if (c.is("<")) return true;
        return c.is("(") && c.is(c.afterBalanced(0), "=>");
    }

    TFunction function(boolean construct, boolean isAbstract) {
        var tps = x.sigs.typeParams();
        var params = x.sigs.params();
        c.expect("=>");
        return new TFunction(tps, params, returnType(), construct, isAbstract);
    }

    TsType returnType() {
        if (c.is("asserts") && c.isIdent(1) && !c.nl(1) && !c.is(1, "is")) {
            c.i++;
            var p = c.take();
            return new TPredicate(p, c.eat("is") ? type() : null, true);
        }
        if (c.isIdent() && c.is(1, "is") && !c.nl(1)) {
            var p = c.take();
            c.i++;
            return new TPredicate(p, type(), false);
        }
        return noCond ? typeNoCond() : type();
    }

    TsType union() {
        c.eat("|");
        var first = intersection();
        if (!c.is("|")) return first;
        var all = new ArrayList<>(List.of(first));
        while (c.eat("|")) all.add(intersection());
        return new TUnion(all);
    }

    TsType intersection() {
        c.eat("&");
        var first = operator();
        if (!c.is("&")) return first;
        var all = new ArrayList<>(List.of(first));
        while (c.eat("&")) all.add(operator());
        return new TIntersection(all);
    }

    TsType operator() {
        if ((c.is("keyof") || c.is("unique") || c.is("readonly")) && (!c.isPunct(1) || c.is(1, "(") || c.is(1, "[") || c.is(1, "{"))) return new TOperator(c.take(), operator());
        if (c.is("infer") && c.isIdent(1)) {
            c.i++;
            return new TInfer(c.ident(), inferConstraint());
        }
        return postfix(x.types.primary());
    }

    TsType inferConstraint() {
        if (!c.is("extends")) return null;
        var mark = c.i;
        c.i++;
        var constraint = typeNoCond();
        if (noCond || !c.is("?")) return constraint;
        c.i = mark;
        return null;
    }

    TsType postfix(TsType t) {
        while (c.is("[") && !c.nl()) {
            if (c.is(1, "]")) {
                c.i += 2;
                t = new TArray(t);
            } else {
                c.i++;
                var idx = type();
                c.expect("]");
                t = new TIndexed(t, idx);
            }
        }
        return t;
    }

    TsType primary() {
        switch (c.kind()) {
            case STRING -> { return new TLiteral(LitKind.STRING, c.take()); }
            case NUMBER -> { return new TLiteral(LitKind.NUMBER, c.take()); }
            case BIGINT -> { return new TLiteral(LitKind.BIGINT, c.take()); }
            case TEMPLATE_FULL -> { return new TTemplate(List.of(c.take()), List.of()); }
            case TEMPLATE_HEAD -> { return x.shapes.template(); }
            default -> {}
        }
        if (c.is("-") && (c.kind(1) == NUMBER || c.kind(1) == BIGINT)) {
            c.i++;
            return new TLiteral(c.kind() == NUMBER ? LitKind.NUMBER : LitKind.BIGINT, "-" + c.take());
        }
        if (c.eat("(")) {
            var t = type();
            c.expect(")");
            return t;
        }
        if (c.is("[")) return x.shapes.tuple();
        if (c.is("{")) return x.shapes.isMappedStart() ? x.shapes.mapped() : new TObject(x.members.body(false));
        if (c.is("typeof")) {
            c.i++;
            if (c.is("import")) return x.shapes.importType(true);
            return new TQuery(qname(), typeArgs());
        }
        if (c.is("import") && c.is(1, "(")) return x.shapes.importType(false);
        if (c.is("true") || c.is("false")) return new TLiteral(LitKind.BOOLEAN, c.take());
        if (c.isIdent()) {
            var name = qname();
            if (KEYWORDS.contains(name) || name.equals("this")) return new TKeyword(name);
            return new TRef(name, typeArgs());
        }
        throw c.error("expected a type");
    }

    String qname() {
        var sb = new StringBuilder(c.ident());
        while (c.is(".") && c.isIdent(1)) {
            c.i++;
            sb.append('.').append(c.take());
        }
        return sb.toString();
    }

    List<TsType> typeArgs() {
        if (!c.is("<") || c.nl()) return List.of();
        c.i++;
        var out = new ArrayList<TsType>();
        while (!c.is(">")) {
            out.add(type());
            if (!c.eat(",")) break;
        }
        c.expect(">");
        return out;
    }
}
