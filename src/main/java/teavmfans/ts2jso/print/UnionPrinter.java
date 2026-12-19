package teavmfans.ts2jso.print;

import module java.base;
import teavmfans.ts2jso.model.*;

import static java.util.stream.Collectors.joining;

/** The body of a union: one record per member, {@code of} to make one in Java, {@code from} to recognise a JavaScript value. */
final class UnionPrinter {
    static final String JS = "teavmfans.ts2jso.runtime.Js", IS = "teavmfans.ts2jso.runtime.Is";
    final JDecl d;
    final Imports imports;

    UnionPrinter(JDecl d, Imports imports) {
        this.d = d;
        this.imports = imports;
    }

    String body() {
        var js = imports.use(JType.JS.name());
        var records = d.cases().stream().map(c -> "    record " + c.name() + "(" + imports.use(c.type()) + " value) implements " + d.name()
                + " { @Override public " + js + " toJs() { return " + imports.use(JS) + ".of(value); } }\n").collect(joining());
        var of = d.cases().stream().map(c -> "    static " + d.name() + " of(" + imports.use(c.type()) + " value) { return new " + c.name() + "(value); }\n").collect(joining());
        var last = d.cases().getLast();
        var tests = d.cases().stream().filter(c -> c.test() != null).map(c -> "        if (" + imports.body(c.test()) + ") return new " + c.name() + "(" + value(c) + ");\n").collect(joining());
        var rest = last.test() == null ? "return new " + last.name() + "(" + value(last) + ");" : "throw " + imports.use(IS) + ".unexpected(\"" + d.name() + "\", js);";
        return records + "\n" + of + "\n    /** The member a JavaScript value is; null for null and undefined. */\n    static " + d.name() + " from(" + js + " js) {\n        if (" + imports.use(IS) + ".missing(js)) return null;\n" + tests + "        " + rest + "\n    }\n";
    }

    String value(JCase c) {
        return switch (c.type().name()) {
            case "java.lang.String" -> imports.use(JS) + ".str(js)";
            case "double" -> imports.use(JS) + ".num(js)";
            case "boolean" -> imports.use(JS) + ".bool(js)";
            case "org.teavm.jso.JSObject" -> "js";
            default -> "(" + imports.use(c.type()) + ") js";
        };
    }
}
