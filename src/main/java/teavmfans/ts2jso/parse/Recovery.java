package teavmfans.ts2jso.parse;

final class Recovery {
    private Recovery() {}

    static void skipStatement(Cursor c) {
        var depth = 0;
        var first = true;
        while (!c.eof()) {
            if (!first && depth == 0 && c.nl() && c.isIdent() && Decls.STARTS.contains(c.text())) return;
            first = false;
            var s = c.isPunct(0) ? c.text() : "";
            switch (s) {
                case "{", "(", "[" -> depth++;
                case "}", ")", "]" -> {
                    if (depth == 0) return;
                    depth--;
                    if (depth == 0 && s.equals("}")) {
                        c.i++;
                        return;
                    }
                }
                case ";" -> {
                    if (depth == 0) {
                        c.i++;
                        return;
                    }
                }
                default -> {}
            }
            c.i++;
        }
    }

    static void skipMember(Cursor c) {
        var start = c.i;
        while (!c.eof() && !c.is("}") && !c.is(";") && !c.is(",") && !(c.i > start && c.nl())) {
            if (c.is("(") || c.is("[") || c.is("{")) c.rawBalanced();
            else c.i++;
        }
        if (c.i == start && !c.is("}")) c.i++;
    }

    static String rawUntil(Cursor c, String a, String b) {
        var sb = new StringBuilder();
        while (!c.eof() && !c.is(a) && !c.is(b) && !c.is("}") && !(c.nl() && c.isIdent() && Decls.STARTS.contains(c.text()))) {
            if (c.is("(") || c.is("[") || c.is("{")) sb.append(c.rawBalanced());
            else sb.append(c.take());
        }
        return sb.toString();
    }
}
