package teavmfans.ts2jso.parse;

public final class ParseError extends RuntimeException {
    final int line;

    ParseError(int line, String message) {
        super(message, null, false, false);
        this.line = line;
    }

    public int line() { return line; }
}
