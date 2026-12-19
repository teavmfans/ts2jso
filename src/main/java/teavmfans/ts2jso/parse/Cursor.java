package teavmfans.ts2jso.parse;

import teavmfans.ts2jso.lex.*;

import static teavmfans.ts2jso.lex.TokKind.*;

final class Cursor {
    final Tokens t;
    int i;

    Cursor(Tokens t) { this.t = t; }

    TokKind kind() { return t.kind(i); }
    TokKind kind(int k) { return t.kind(i + k); }
    String text() { return t.text(i); }
    String text(int k) { return t.text(i + k); }
    boolean nl() { return t.nlBefore(i); }
    boolean nl(int k) { return t.nlBefore(i + k); }
    int line() { return t.line(i); }
    String doc() { return t.doc(i); }
    boolean eof() { return kind() == EOF; }

    boolean is(String s) { return is(0, s); }

    boolean is(int k, String s) {
        var kd = kind(k);
        return (kd == IDENT || kd == PUNCT) && text(k).equals(s);
    }

    boolean isIdent() { return kind() == IDENT; }
    boolean isIdent(int k) { return kind(k) == IDENT; }
    boolean isPunct(int k) { return kind(k) == PUNCT; }

    boolean eat(String s) {
        if (!is(s)) return false;
        i++;
        return true;
    }

    void expect(String s) {
        if (!eat(s)) throw error("expected '" + s + "'");
    }

    String ident() {
        if (!isIdent()) throw error("expected an identifier");
        return t.text(i++);
    }

    String string() {
        if (kind() != STRING) throw error("expected a string");
        return t.text(i++);
    }

    String take() { return t.text(i++); }

    int afterBalanced(int k) {
        var depth = 0;
        do {
            if (kind(k) == EOF) return k;
            if (isPunct(k)) switch (text(k)) {
                case "(", "[", "{" -> depth++;
                case ")", "]", "}" -> depth--;
                default -> {}
            }
            k++;
        } while (depth > 0);
        return k;
    }

    String rawBalanced() {
        var end = afterBalanced(0);
        var sb = new StringBuilder();
        while (i < t.size() - 1 && end-- > 0) sb.append(take());
        return sb.toString();
    }

    ParseError error(String msg) { return new ParseError(line(), msg + ", found " + describe()); }

    String describe() {
        return eof() ? "end of file" : kind() == STRING ? "\"" + text() + "\"" : "'" + text() + "'";
    }
}
