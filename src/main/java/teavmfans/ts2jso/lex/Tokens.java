package teavmfans.ts2jso.lex;

import module java.base;

public final class Tokens {
    TokKind[] kinds = new TokKind[4096];
    String[] texts = new String[4096];
    String[] docs = new String[4096];
    int[] lines = new int[4096];
    boolean[] nl = new boolean[4096];
    int size;
    final List<String> references = new ArrayList<>();

    void add(TokKind kind, String text, int line, boolean nlBefore, String doc) {
        if (size == kinds.length) grow();
        kinds[size] = kind;
        texts[size] = text;
        lines[size] = line;
        nl[size] = nlBefore;
        docs[size] = doc;
        size++;
    }

    void grow() {
        var n = size * 2;
        kinds = Arrays.copyOf(kinds, n);
        texts = Arrays.copyOf(texts, n);
        docs = Arrays.copyOf(docs, n);
        lines = Arrays.copyOf(lines, n);
        nl = Arrays.copyOf(nl, n);
    }

    int at(int i) { return Math.min(i, size - 1); }

    public int size() { return size; }
    public TokKind kind(int i) { return kinds[at(i)]; }
    public String text(int i) { return texts[at(i)]; }
    public String doc(int i) { return docs[at(i)]; }
    public int line(int i) { return lines[at(i)]; }
    public boolean nlBefore(int i) { return nl[at(i)]; }
    public List<String> references() { return references; }
}
