package teavmfans.ts2jso.parse;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.lex.Lexer;

public final class DtsParser {
    private DtsParser() {}

    public static ParseResult parse(String file, String text) {
        var tokens = Lexer.lex(text);
        var x = new Ctx(file, new Cursor(tokens));
        var decls = x.decls.statements(false);
        return new ParseResult(file, decls, tokens.references(), x.diags);
    }

    public static TsType parseType(String type) {
        var result = parse("<type>", "type T = " + type + ";");
        return result.diagnostics().isEmpty() && result.decls().size() == 1 && result.decls().getFirst() instanceof DTypeAlias a ? a.type() : null;
    }

    public static ParseResult parse(Path path) throws IOException {
        return parse(path.toString(), Files.readString(path));
    }
}
