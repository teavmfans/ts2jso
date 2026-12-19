package teavmfans.ts2jso.check;

import module java.base;
import teavmfans.ts2jso.model.*;

/** A program that calls every generated method once. It is never run: compiling it shows whether TeaVM accepts them all. */
final class Probe {
    static final int PER_FILE = 60;
    static final String PKG = "teavmfans.ts2jso.probe", MAIN = PKG + ".Probe";
    int calls;

    Map<String, String> sources(List<JDecl> decls) {
        var out = new TreeMap<String, String>();
        var runs = new StringBuilder();
        var real = decls.stream().filter(d -> d.kind() != DeclKind.CONSTANTS).toList();
        for (var i = 0; i < real.size(); i += PER_FILE) {
            var name = "Probe" + i / PER_FILE;
            var body = new StringBuilder("package " + PKG + ";\n\n@SuppressWarnings({\"unchecked\", \"rawtypes\"})\nfinal class " + name + " {\n    static <T> T any() { return (T) teavmfans.ts2jso.runtime.Js.get(null, \"x\"); }\n\n");
            var part = real.subList(i, Math.min(real.size(), i + PER_FILE));
            for (var k = 0; k < part.size(); k++) body.append("    static void p").append(k).append("() {\n").append(calls(part.get(k))).append("    }\n");
            body.append("\n    static void run() { ").append(IntStream.range(0, part.size()).mapToObj(k -> "p" + k + "();").collect(Collectors.joining(" "))).append(" }\n}\n");
            out.put(PKG.replace('.', '/') + "/" + name + ".java", body.toString());
            runs.append("        ").append(name).append(".run();\n");
        }
        out.put(PKG.replace('.', '/') + "/Probe.java", "package " + PKG + ";\n\npublic final class Probe {\n    public static void main(String[] args) {\n        if (args.length < 1000) return;\n" + runs + "    }\n}\n");
        return out;
    }

    String calls(JDecl d) {
        var out = new StringBuilder("        " + d.fullName() + " x = any();\n");
        if (d.data()) out.append("        ").append(d.fullName()).append(".create();\n");
        if (d.kind() == DeclKind.UNION) {
            calls++;
            out.append("        ").append(d.fullName()).append(".from(x.toJs());\n");
            d.cases().forEach(c -> out.append("        ").append(d.fullName()).append(".of(").append(value(c.type())).append(");\n"));
        }
        for (var m : d.methods()) {
            if (m.isPrivate()) continue;
            calls++;
            var args = m.params().stream().map(p -> value(p.type())).collect(Collectors.joining(", ", "(", ");\n"));
            if (m.varargs()) args = m.params().subList(0, m.params().size() - 1).stream().map(p -> value(p.type())).collect(Collectors.joining(", ", "(", ");\n"));
            out.append("        ").append(m.kind() == MethodKind.CONSTRUCTOR ? "new " + d.fullName() : (m.isStatic() ? d.fullName() : "x") + "." + m.name()).append(args);
        }
        return out.toString();
    }

    static String value(JType t) {
        return switch (t.name()) {
            case "double" -> "1.5";
            case "int" -> "1";
            case "boolean" -> "true";
            case "java.lang.String" -> "\"s\"";
            default -> "(" + (t.isVariable() ? JType.JS.name() : t.name()) + ") any()";
        };
    }
}
