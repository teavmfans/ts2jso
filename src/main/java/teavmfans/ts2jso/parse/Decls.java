package teavmfans.ts2jso.parse;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.ast.Modifier;

final class Decls {
    static final Set<String> DECL_MODS = Set.of("export", "declare", "default", "abstract", "async");
    static final Set<String> STARTS = Set.of("export", "declare", "interface", "class", "type", "function", "var", "let",
            "const", "enum", "namespace", "module", "import", "abstract", "global");

    final Ctx x;
    final Cursor c;

    Decls(Ctx x) {
        this.x = x;
        this.c = x.c;
    }

    List<TsDecl> statements(boolean block) {
        var out = new ArrayList<TsDecl>();
        while (!c.eof() && !(block && c.is("}"))) {
            var start = c.i;
            try {
                if (!c.eat(";")) statement(out);
            } catch (ParseError e) {
                x.report(e);
                c.i = start;
                Recovery.skipStatement(c);
                if (c.i == start) c.i++;
            }
        }
        return out;
    }

    void statement(List<TsDecl> out) {
        var doc = c.doc();
        var line = c.line();
        if (c.is("export") && x.modules.exportForm(doc, line, out)) return;
        if (c.is("import") && !c.is(1, "(")) {
            out.add(x.modules.importDecl(doc, line, EnumSet.noneOf(Modifier.class)));
            return;
        }
        var mods = EnumSet.noneOf(Modifier.class);
        while (c.isIdent() && DECL_MODS.contains(c.text()) && c.isIdent(1) && !c.nl(1)) mods.add(Modifier.valueOf(c.take().toUpperCase()));
        if (c.is("const") && c.is(1, "enum")) {
            c.i++;
            mods.add(Modifier.CONST);
        }
        if (mods.contains(Modifier.EXPORT) && c.is("import")) {
            out.add(x.modules.importDecl(doc, line, mods));
            return;
        }
        var kw = c.isIdent() ? c.text() : "";
        switch (kw) {
            case "interface" -> out.add(iface(doc, mods, line));
            case "class" -> out.add(klass(doc, mods, line));
            case "type" -> out.add(alias(doc, mods, line));
            case "function" -> {
                c.i++;
                var name = c.isIdent() ? c.take() : "default";
                out.add(new DFunction(doc, mods, line, name, x.sigs.sig()));
            }
            case "var", "let", "const" -> vars(doc, mods, line, out);
            case "enum" -> out.add(x.modules.enumDecl(doc, mods, line));
            case "namespace", "module" -> out.add(namespace(doc, mods, line));
            case "global" -> {
                c.i++;
                c.expect("{");
                var body = statements(true);
                c.expect("}");
                out.add(new DGlobal(doc, mods, line, "global", body));
            }
            default -> throw c.error("expected a declaration");
        }
    }

    TsDecl iface(String doc, Set<Modifier> mods, int line) {
        c.expect("interface");
        var name = c.ident();
        var tps = x.sigs.typeParams();
        var heritage = new ArrayList<TsType>();
        if (c.eat("extends")) do heritage.add(x.types.type()); while (c.eat(","));
        return new DInterface(doc, mods, line, name, tps, heritage, x.members.body(false));
    }

    TsDecl klass(String doc, Set<Modifier> mods, int line) {
        c.expect("class");
        var name = c.isIdent() && !c.is("extends") && !c.is("implements") ? c.take() : "default";
        var tps = x.sigs.typeParams();
        var superClass = c.eat("extends") ? x.types.type() : null;
        var impls = new ArrayList<TsType>();
        if (c.eat("implements")) do impls.add(x.types.type()); while (c.eat(","));
        return new DClass(doc, mods, line, name, tps, superClass, impls, x.members.body(true));
    }

    TsDecl alias(String doc, Set<Modifier> mods, int line) {
        c.expect("type");
        var name = c.ident();
        var tps = x.sigs.typeParams();
        c.expect("=");
        return new DTypeAlias(doc, mods, line, name, tps, x.types.type());
    }

    void vars(String doc, Set<Modifier> mods, int line, List<TsDecl> out) {
        var kind = c.take();
        do {
            var name = c.ident();
            c.eat("?");
            c.eat("!");
            var type = c.eat(":") ? x.types.type() : null;
            String init = null;
            if (c.eat("=")) init = Recovery.rawUntil(c, ",", ";");
            out.add(new DVar(doc, mods, line, name, kind, type, init));
        } while (c.eat(","));
    }

    TsDecl namespace(String doc, Set<Modifier> mods, int line) {
        c.i++;
        if (c.kind() == teavmfans.ts2jso.lex.TokKind.STRING) {
            var name = c.take();
            if (!c.is("{")) return new DModule(doc, mods, line, name, null);
            c.i++;
            var body = statements(true);
            c.expect("}");
            return new DModule(doc, mods, line, name, body);
        }
        var parts = new ArrayList<>(List.of(c.ident()));
        while (c.eat(".")) parts.add(c.ident());
        c.expect("{");
        List<TsDecl> body = statements(true);
        c.expect("}");
        for (var k = parts.size() - 1; k > 0; k--) body = List.of(new DNamespace(null, EnumSet.of(Modifier.EXPORT), line, parts.get(k), body));
        return new DNamespace(doc, mods, line, parts.getFirst(), body);
    }
}
