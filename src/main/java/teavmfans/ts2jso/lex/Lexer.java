package teavmfans.ts2jso.lex;

import module java.base;

import static teavmfans.ts2jso.lex.TokKind.*;
import static teavmfans.ts2jso.lex.LexText.*;

public final class Lexer {
    final String src;
    final Tokens out = new Tokens();
    final ArrayDeque<Integer> templateDepths = new ArrayDeque<>();
    int pos, line = 1, braceDepth;
    boolean nl;
    String doc;

    Lexer(String src) { this.src = src; }

    public static Tokens lex(String src) { return new Lexer(src).run(); }

    Tokens run() {
        while (true) {
            skipTrivia();
            if (pos >= src.length()) {
                emit(EOF, "");
                return out;
            }
            next();
        }
    }

    void emit(TokKind kind, String text) {
        out.add(kind, text, line, nl, doc);
        nl = false;
        doc = null;
    }

    char at(int k) { return pos + k < src.length() ? src.charAt(pos + k) : '\0'; }

    void next() {
        var c = at(0);
        if (c == '`') template(true);
        else if (c == '}' && !templateDepths.isEmpty() && templateDepths.peek() == braceDepth) {
            templateDepths.pop();
            template(false);
        } else if (c == '"' || c == '\'') string(c);
        else if (isDigit(c) || (c == '.' && isDigit(at(1)))) number();
        else if (c == '#' && isIdStart(at(1))) {
            var start = pos++;
            scanIdent();
            emit(PRIVATE_NAME, src.substring(start, pos));
        } else if (isIdStart(c) || c == '\\') emit(IDENT, scanIdent());
        else punct(c);
    }

    String scanIdent() {
        var sb = new StringBuilder();
        while (pos < src.length()) {
            var c = at(0);
            if (c == '\\' && at(1) == 'u') {
                var end = src.indexOf(at(2) == '{' ? '}' : '\0', pos);
                var hex = at(2) == '{' ? src.substring(pos + 3, end) : src.substring(pos + 2, pos + 6);
                sb.appendCodePoint(Integer.parseInt(hex, 16));
                pos = at(2) == '{' ? end + 1 : pos + 6;
            } else if (sb.isEmpty() ? isIdStart(c) : isIdPart(c)) {
                sb.append(c);
                pos++;
            } else break;
        }
        return sb.toString();
    }

    void punct(char c) {
        if (src.startsWith("...", pos)) {
            pos += 3;
            emit(PUNCT, "...");
            return;
        }
        if (src.startsWith("=>", pos)) {
            pos += 2;
            emit(PUNCT, "=>");
            return;
        }
        if (c == '{') braceDepth++;
        if (c == '}') braceDepth--;
        pos++;
        emit(PUNCT, String.valueOf(c));
    }

    void string(char quote) {
        var sb = new StringBuilder();
        pos++;
        while (pos < src.length() && at(0) != quote) {
            if (at(0) == '\\') pos = unescape(src, pos, sb);
            else {
                if (at(0) == '\n') line++;
                sb.append(at(0));
                pos++;
            }
        }
        pos++;
        emit(STRING, sb.toString());
    }

    void template(boolean start) {
        var sb = new StringBuilder();
        pos++;
        while (pos < src.length()) {
            var c = at(0);
            if (c == '`') {
                pos++;
                emit(start ? TEMPLATE_FULL : TEMPLATE_TAIL, sb.toString());
                return;
            }
            if (c == '$' && at(1) == '{') {
                pos += 2;
                emit(start ? TEMPLATE_HEAD : TEMPLATE_MID, sb.toString());
                templateDepths.push(braceDepth);
                return;
            }
            if (c == '\\') pos = unescape(src, pos, sb);
            else {
                if (c == '\n') line++;
                sb.append(c);
                pos++;
            }
        }
        emit(start ? TEMPLATE_FULL : TEMPLATE_TAIL, sb.toString());
    }

    void number() {
        var start = pos;
        if (at(0) == '0' && "xXbBoO".indexOf(at(1)) >= 0) {
            pos += 2;
            while (isHexDigit(at(0)) || at(0) == '_') pos++;
        } else {
            while (isDigit(at(0)) || at(0) == '_') pos++;
            if (at(0) == '.') pos++;
            while (isDigit(at(0)) || at(0) == '_') pos++;
            if ((at(0) == 'e' || at(0) == 'E') && (isDigit(at(1)) || ((at(1) == '+' || at(1) == '-') && isDigit(at(2))))) {
                pos += 2;
                while (isDigit(at(0))) pos++;
            }
        }
        var big = at(0) == 'n';
        var text = src.substring(start, pos).replace("_", "");
        if (big) pos++;
        emit(big ? BIGINT : NUMBER, text);
    }

    void skipTrivia() {
        while (pos < src.length()) {
            var c = at(0);
            if (c == '\n') {
                line++;
                nl = true;
                pos++;
            } else if (Character.isWhitespace(c) || c == '﻿' || Character.isSpaceChar(c)) pos++;
            else if (c == '/' && at(1) == '/') lineComment();
            else if (c == '/' && at(1) == '*') blockComment();
            else return;
        }
    }

    void lineComment() {
        var end = src.indexOf('\n', pos);
        if (end < 0) end = src.length();
        var text = src.substring(pos, end);
        if (text.startsWith("///") && text.substring(3).strip().startsWith("<reference")) out.references.add(text.substring(3).strip());
        pos = end;
    }

    void blockComment() {
        var end = src.indexOf("*/", pos + 2);
        if (end < 0) end = src.length() - 2;
        var text = src.substring(pos, end + 2);
        if (text.startsWith("/**") && !text.equals("/**/")) doc = text;
        line += (int) text.chars().filter(ch -> ch == '\n').count();
        if (text.indexOf('\n') >= 0) nl = true;
        pos = end + 2;
    }
}
