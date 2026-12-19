package teavmfans.ts2jso.parse;

import module java.base;
import teavmfans.ts2jso.ast.*;

final class Sigs {
    static final Set<String> PARAM_MODS = Set.of("public", "private", "protected", "readonly", "override");

    final Ctx x;
    final Cursor c;

    Sigs(Ctx x) {
        this.x = x;
        this.c = x.c;
    }

    TFunction sig() {
        var tps = typeParams();
        var params = params();
        var ret = c.eat(":") ? x.types.returnType() : null;
        return new TFunction(tps, params, ret, false, false);
    }

    List<TypeParam> typeParams() {
        if (!c.is("<")) return List.of();
        c.i++;
        var out = new ArrayList<TypeParam>();
        while (!c.is(">")) {
            var mods = EnumSet.noneOf(Modifier.class);
            while ((c.is("const") || c.is("in") || c.is("out")) && c.isIdent(1)) mods.add(Modifier.valueOf(c.take().toUpperCase()));
            var name = c.ident();
            var constraint = c.eat("extends") ? x.types.type() : null;
            var def = c.eat("=") ? x.types.type() : null;
            out.add(new TypeParam(mods, name, constraint, def));
            if (!c.eat(",")) break;
        }
        c.expect(">");
        return out;
    }

    List<Param> params() {
        c.expect("(");
        var out = paramList(")");
        c.expect(")");
        return out;
    }

    List<Param> paramList(String close) {
        var out = new ArrayList<Param>();
        while (!c.is(close)) {
            var mods = EnumSet.noneOf(Modifier.class);
            while (PARAM_MODS.contains(c.text()) && c.isIdent() && (c.isIdent(1) || c.is(1, "{") || c.is(1, "[") || c.is(1, "...")))
                mods.add(Modifier.valueOf(c.take().toUpperCase()));
            var rest = c.eat("...");
            var name = (c.is("{") || c.is("[")) ? c.rawBalanced() : c.ident();
            var optional = c.eat("?");
            var type = c.eat(":") ? x.types.type() : null;
            if (c.eat("=")) skipInitializer(close);
            out.add(new Param(mods, name, type, optional, rest));
            if (!c.eat(",")) break;
        }
        return out;
    }

    void skipInitializer(String close) {
        while (!c.eof() && !c.is(",") && !c.is(close)) {
            if (c.is("(") || c.is("[") || c.is("{")) c.rawBalanced();
            else c.i++;
        }
    }
}
