package teavmfans.ts2jso.parse;

import module java.base;
import teavmfans.ts2jso.ast.*;

import static teavmfans.ts2jso.lex.TokKind.*;

final class Shapes {
    final Ctx x;
    final Cursor c;

    Shapes(Ctx x) {
        this.x = x;
        this.c = x.c;
    }

    TsType tuple() {
        c.expect("[");
        var out = new ArrayList<TupleElem>();
        while (!c.is("]")) {
            var rest = c.eat("...");
            String name = null;
            var optional = false;
            if (c.isIdent() && (c.is(1, ":") || (c.is(1, "?") && c.is(2, ":")))) {
                name = c.take();
                optional = c.eat("?");
                c.expect(":");
            }
            var t = x.types.type();
            if (name == null && c.eat("?")) optional = true;
            out.add(new TupleElem(name, t, optional, rest));
            if (!c.eat(",")) break;
        }
        c.expect("]");
        return new TTuple(out);
    }

    boolean isMappedStart() {
        var k = 1;
        if (c.is(k, "+") || c.is(k, "-")) k++;
        if (c.is(k, "readonly")) k++;
        return c.is(k, "[") && c.isIdent(k + 1) && c.is(k + 2, "in");
    }

    TsType mapped() {
        c.expect("{");
        var ro = (c.is("+") || c.is("-")) ? c.take() : "";
        ro = c.eat("readonly") ? ro + "readonly" : null;
        c.expect("[");
        var key = c.ident();
        c.expect("in");
        var in = x.types.type();
        var as = c.eat("as") ? x.types.type() : null;
        c.expect("]");
        var opt = (c.is("+") || c.is("-")) ? c.take() : "";
        opt = c.eat("?") ? opt + "?" : null;
        var value = c.eat(":") ? x.types.type() : null;
        if (!c.eat(";")) c.eat(",");
        c.expect("}");
        return new TMapped(key, in, as, value, ro, opt);
    }

    TsType template() {
        var texts = new ArrayList<>(List.of(c.take()));
        var types = new ArrayList<TsType>();
        while (true) {
            types.add(x.types.type());
            var k = c.kind();
            if (k != TEMPLATE_MID && k != TEMPLATE_TAIL) throw c.error("expected the rest of a template literal type");
            texts.add(c.take());
            if (k == TEMPLATE_TAIL) return new TTemplate(texts, types);
        }
    }

    TsType importType(boolean typeof) {
        c.expect("import");
        c.expect("(");
        var module = c.string();
        if (c.eat(",")) c.rawBalanced();
        c.eat(",");
        c.expect(")");
        var qualifier = c.eat(".") ? x.types.qname() : null;
        return new TImportType(typeof, module, qualifier, x.types.typeArgs());
    }
}
