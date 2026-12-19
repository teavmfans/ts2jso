package teavmfans.ts2jso.parse;

import module java.base;

final class Ctx {
    final String file;
    final Cursor c;
    final List<Diagnostic> diags = new ArrayList<>();
    final Types types;
    final Sigs sigs;
    final Shapes shapes;
    final Members members;
    final Decls decls;
    final Modules modules;

    Ctx(String file, Cursor c) {
        this.file = file;
        this.c = c;
        types = new Types(this);
        sigs = new Sigs(this);
        shapes = new Shapes(this);
        members = new Members(this);
        decls = new Decls(this);
        modules = new Modules(this);
    }

    void report(ParseError e) { diags.add(new Diagnostic().file(file).line(e.line()).message(e.getMessage())); }
}
