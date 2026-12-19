package teavmfans.ts2jso.lex;

final class LexText {
    private LexText() {}

    static boolean isDigit(char c) { return c >= '0' && c <= '9'; }

    static boolean isHexDigit(char c) { return isDigit(c) || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F'); }

    static boolean isIdStart(char c) { return c == '$' || c == '_' || Character.isLetter(c) || Character.isJavaIdentifierStart(c) && c > 127; }

    static boolean isIdPart(char c) { return isIdStart(c) || isDigit(c) || c == '‌' || c == '‍' || c > 127 && Character.isJavaIdentifierPart(c); }

    static int unescape(String src, int pos, StringBuilder sb) {
        var c = pos + 1 < src.length() ? src.charAt(pos + 1) : '\\';
        switch (c) {
            case 'n' -> sb.append('\n');
            case 't' -> sb.append('\t');
            case 'r' -> sb.append('\r');
            case 'b' -> sb.append('\b');
            case 'f' -> sb.append('\f');
            case 'v' -> sb.append('\u000B');
            case '0' -> sb.append('\0');
            case '\r', '\n' -> { return pos + (c == '\r' && pos + 2 < src.length() && src.charAt(pos + 2) == '\n' ? 3 : 2); }
            case 'x' -> {
                sb.append((char) Integer.parseInt(src.substring(pos + 2, pos + 4), 16));
                return pos + 4;
            }
            case 'u' -> {
                if (src.charAt(pos + 2) == '{') {
                    var end = src.indexOf('}', pos);
                    sb.appendCodePoint(Integer.parseInt(src.substring(pos + 3, end), 16));
                    return end + 1;
                }
                sb.append((char) Integer.parseInt(src.substring(pos + 2, pos + 6), 16));
                return pos + 6;
            }
            default -> sb.append(c);
        }
        return pos + 2;
    }
}
