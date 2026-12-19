package teavmfans.ts2jso.parse;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.ast.Modifier;

import static teavmfans.ts2jso.lex.TokKind.*;

final class Members {
    static final Set<String> MEMBER_MODS = Set.of("static", "readonly", "public", "private", "protected", "abstract",
            "declare", "override", "accessor", "async");

    final Ctx x;
    final Cursor c;

    Members(Ctx x) {
        this.x = x;
        this.c = x.c;
    }

    List<TsMember> body(boolean inClass) {
        c.expect("{");
        var out = new ArrayList<TsMember>();
        while (!c.is("}") && !c.eof()) {
            if (c.eat(";") || c.eat(",")) continue;
            var start = c.i;
            try {
                out.add(member(inClass));
            } catch (ParseError e) {
                x.report(e);
                c.i = start;
                Recovery.skipMember(c);
            }
            if (!c.eat(";")) c.eat(",");
        }
        c.expect("}");
        return out;
    }

    TsMember member(boolean inClass) {
        var doc = c.doc();
        if (c.is("(") || c.is("<")) return new MCall(doc, x.sigs.sig());
        if (c.is("new") && (c.is(1, "(") || c.is(1, "<"))) {
            c.i++;
            return new MConstruct(doc, x.sigs.sig());
        }
        var mods = modifiers();
        if (c.is("[") && isIndexSignature()) return index(doc, mods);
        if ((c.is("get") || c.is("set")) && startsName(1)) return accessor(doc, mods);
        if (inClass && c.is("constructor") && (c.is(1, "(") || c.is(1, "<"))) {
            c.i++;
            x.sigs.typeParams();
            return new MConstructor(doc, mods, x.sigs.params());
        }
        var kind = nameKind();
        var name = name();
        var optional = c.eat("?");
        c.eat("!");
        if (c.is("(") || c.is("<")) return new MMethod(doc, mods, name, kind, optional, x.sigs.sig());
        var type = c.eat(":") ? x.types.type() : null;
        if (c.eat("=")) Recovery.rawUntil(c, ";", ",");
        return new MProperty(doc, mods, name, kind, optional, type);
    }

    Set<Modifier> modifiers() {
        var mods = EnumSet.noneOf(Modifier.class);
        while (c.isIdent() && MEMBER_MODS.contains(c.text()) && startsName(1) && !c.nl(1)) mods.add(Modifier.valueOf(c.take().toUpperCase()));
        return mods;
    }

    boolean startsName(int k) {
        var kind = c.kind(k);
        return kind == IDENT || kind == STRING || kind == NUMBER || kind == PRIVATE_NAME || c.is(k, "[");
    }

    boolean isIndexSignature() {
        var k = 1;
        while (c.isIdent(k) && MEMBER_MODS.contains(c.text(k)) && c.isIdent(k + 1)) k++;
        return c.isIdent(k) && (c.is(k + 1, ":") || c.is(k + 1, ","));
    }

    TsMember index(String doc, Set<Modifier> mods) {
        c.expect("[");
        var params = x.sigs.paramList("]");
        c.expect("]");
        c.eat("?");
        var type = c.eat(":") ? x.types.type() : null;
        return new MIndex(doc, mods, params, type);
    }

    TsMember accessor(String doc, Set<Modifier> mods) {
        var get = c.take().equals("get");
        var kind = nameKind();
        var name = name();
        var sig = x.sigs.sig();
        if (get) return new MGetter(doc, mods, name, kind, sig.returns());
        return new MSetter(doc, mods, name, kind, sig.params().isEmpty() ? null : sig.params().getFirst());
    }

    NameKind nameKind() {
        return switch (c.kind()) {
            case STRING -> NameKind.STRING;
            case NUMBER, BIGINT -> NameKind.NUMBER;
            case PRIVATE_NAME -> NameKind.PRIVATE;
            default -> c.is("[") ? NameKind.COMPUTED : NameKind.IDENT;
        };
    }

    String name() {
        if (c.is("[")) {
            var raw = c.rawBalanced();
            return raw.substring(1, raw.length() - 1);
        }
        return switch (c.kind()) {
            case IDENT, STRING, NUMBER, BIGINT, PRIVATE_NAME -> c.take();
            default -> throw c.error("expected a member name");
        };
    }
}
