package teavmfans.ts2jso.parse;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.ast.Modifier;

import static teavmfans.ts2jso.lex.TokKind.*;

final class Modules {
    final Ctx x;
    final Cursor c;

    Modules(Ctx x) {
        this.x = x;
        this.c = x.c;
    }

    static Set<Modifier> none() { return EnumSet.noneOf(Modifier.class); }

    boolean exportForm(String doc, int line, List<TsDecl> out) {
        var typeOnly = c.is(1, "type") && (c.is(2, "{") || c.is(2, "*"));
        var k = typeOnly ? 2 : 1;
        if (c.is(k, "=")) {
            c.i += 2;
            out.add(new DExportAssign(doc, none(), line, Recovery.rawUntil(c, ";", ";"), false));
        } else if (c.is(k, "{")) {
            c.i += k;
            var specs = specs();
            var from = c.eat("from") ? c.string() : null;
            attributes();
            out.add(new DExport(doc, none(), line, null, typeOnly, specs, from));
        } else if (c.is(k, "*")) {
            c.i += k + 1;
            var alias = c.eat("as") ? c.take() : null;
            c.expect("from");
            out.add(new DExportStar(doc, none(), line, alias, c.string()));
            attributes();
        } else if (c.is(1, "as") && c.is(2, "namespace")) {
            c.i += 3;
            out.add(new DExportAsNamespace(doc, none(), line, c.ident()));
        } else if (c.is(1, "default") && !(c.isIdent(2) && Decls.STARTS.contains(c.text(2)) && !c.is(3, ";"))) {
            c.i += 2;
            out.add(new DExportAssign(doc, none(), line, Recovery.rawUntil(c, ";", ";"), true));
        } else return false;
        return true;
    }

    List<ImportSpec> specs() {
        c.expect("{");
        var out = new ArrayList<ImportSpec>();
        while (!c.is("}")) {
            var typeOnly = c.is("type") && (c.isIdent(1) || c.kind(1) == STRING) && !c.is(1, "as");
            if (typeOnly) c.i++;
            var name = c.take();
            var alias = c.eat("as") ? c.take() : null;
            out.add(new ImportSpec(name, alias, typeOnly));
            if (!c.eat(",")) break;
        }
        c.expect("}");
        return out;
    }

    void attributes() {
        if ((c.is("with") || c.is("assert")) && c.is(1, "{") && !c.nl()) {
            c.i++;
            c.rawBalanced();
        }
    }

    TsDecl importDecl(String doc, int line, Set<Modifier> mods) {
        c.expect("import");
        if (c.kind() == STRING) {
            var module = c.take();
            attributes();
            return new DImport(doc, mods, line, null, false, null, List.of(), module);
        }
        var typeOnly = c.is("type") && (c.isIdent(1) || c.is(1, "{") || c.is(1, "*")) && !c.is(1, "from") && !c.is(1, "=");
        if (typeOnly) c.i++;
        String name = null, ns = null;
        List<ImportSpec> named = List.of();
        if (c.isIdent() && !c.is("from")) {
            name = c.take();
            if (c.eat("=")) return importEquals(doc, mods, line, name);
            c.eat(",");
        }
        if (c.eat("*")) {
            c.expect("as");
            ns = c.ident();
        } else if (c.is("{")) named = specs();
        c.expect("from");
        var module = c.string();
        attributes();
        return new DImport(doc, mods, line, name, typeOnly, ns, named, module);
    }

    TsDecl importEquals(String doc, Set<Modifier> mods, int line, String name) {
        if (c.is("require") && c.is(1, "(")) {
            c.i += 2;
            var module = c.string();
            c.expect(")");
            return new DImportEquals(doc, mods, line, name, module, null);
        }
        return new DImportEquals(doc, mods, line, name, null, x.types.qname());
    }

    TsDecl enumDecl(String doc, Set<Modifier> mods, int line) {
        c.expect("enum");
        var name = c.ident();
        c.expect("{");
        var members = new ArrayList<EnumMember>();
        while (!c.is("}")) {
            var member = x.members.name();
            var init = c.eat("=") ? Recovery.rawUntil(c, ",", "}") : null;
            members.add(new EnumMember(member, init));
            if (!c.eat(",")) break;
        }
        c.expect("}");
        return new DEnum(doc, mods, line, name, members);
    }
}
