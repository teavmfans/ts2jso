package teavmfans.ts2jso.print;

import module java.base;
import teavmfans.ts2jso.model.*;

import static java.util.stream.Collectors.joining;

/** Writes one {@link JDecl} as a Java source file. */
public final class JavaPrinter {
    final JDecl d;
    final Imports imports;

    JavaPrinter(JDecl d) {
        this.d = d;
        this.imports = new Imports(d);
    }

    public static String print(JDecl d) { return new JavaPrinter(d).file(); }

    String file() {
        var body = doc() + annotations() + head() + " {\n" + switch (d.kind()) {
            case UNION -> new UnionPrinter(d, imports).body();
            case CONSTANTS -> constants();
            default -> members();
        } + "}\n";
        var lines = imports.lines();
        return "package " + d.pkg() + ";\n\n" + lines + (lines.isEmpty() ? "" : "\n") + body;
    }

    String doc() { return Javadoc.of(d.doc(), d.line() == null ? null : teavmfans.ts2jso.lower.Ts.plain(d.id()) + ", line " + d.line() + " of the TypeScript declarations.", ""); }

    String annotations() {
        var out = new StringBuilder();
        if (d.kind() == DeclKind.FUNCTOR) out.append("@").append(use("org.teavm.jso.JSFunctor")).append("\n");
        if (d.kind() != DeclKind.CLASS && d.kind() != DeclKind.STATICS) return out.toString();
        var args = new ArrayList<String>();
        if (d.jsName() != null && !d.jsName().equals(d.name())) args.add("name = " + TypePrinter.quote(d.jsName()));
        if (d.transparent()) args.add("transparent = true");
        if (d.kind() == DeclKind.CLASS || !args.isEmpty()) out.append("@").append(use("org.teavm.jso.JSClass")).append(args.isEmpty() ? "" : "(" + String.join(", ", args) + ")").append("\n");
        if (d.module() != null) out.append("@").append(use("org.teavm.jso.JSModule")).append("(").append(TypePrinter.quote(d.module())).append(")\n");
        return out.toString();
    }

    String head() {
        var vars = typeVars(d.typeVars());
        var ifaces = d.interfaces().stream().map(imports::use).collect(joining(", "));
        return switch (d.kind()) {
            case INTERFACE, FUNCTOR -> "public interface " + d.name() + vars + " extends " + (ifaces.isEmpty() ? use(JType.JS.name()) : ifaces);
            case UNION -> "public sealed interface " + d.name() + " extends " + use("teavmfans.ts2jso.runtime.JSUnion");
            case CONSTANTS -> "public final class " + d.name();
            case CLASS, STATICS -> "public " + (d.isAbstract() ? "abstract " : "") + "class " + d.name() + vars
                    + (d.superClass() == null ? "" : " extends " + imports.use(d.superClass()))
                    + (ifaces.isEmpty() ? d.superClass() == null ? " implements " + use(JType.JS.name()) : "" : " implements " + ifaces);
        };
    }

    String typeVars(List<String> vars) { return vars.isEmpty() ? "" : vars.stream().map(v -> v + " extends " + use(JType.JS.name())).collect(joining(", ", "<", ">")); }
    String use(String full) { return imports.use(full); }

    String members() {
        var out = new StringBuilder();
        if (d.kind() == DeclKind.STATICS || d.kind() == DeclKind.CLASS && d.methods().stream().noneMatch(m -> m.kind() == MethodKind.CONSTRUCTOR && m.params().isEmpty()))
            out.append("    protected ").append(d.name()).append("() {}\n");
        if (d.data()) {
            var self = imports.use(d.type());
            var vars = typeVars(d.typeVars());
            out.append("    static ").append(vars).append(vars.isEmpty() ? "" : " ").append(self).append(" create() { return ").append(use("org.teavm.jso.core.JSObjects")).append(".create(); }\n");
        }
        d.methods().forEach(m -> out.append(method(m)));
        if (d.converter() != null) {
            var vars = typeVars(d.typeVars());
            out.append("\n    /** A lambda as a JavaScript function, for the places that take any function. */\n    static ").append(vars).append(vars.isEmpty() ? "" : " ").append(use("org.teavm.jso.core.JSFunction")).append(" js(").append(imports.use(d.type())).append(" f) { return ").append(use(d.converter())).append(".of(f); }\n");
        }
        return out.toString();
    }

    String method(JMethod m) {
        var out = new StringBuilder(Javadoc.of(m.doc(), null, "    "));
        var params = new ArrayList<String>();
        for (var i = 0; i < m.params().size(); i++) {
            var p = m.params().get(i);
            params.add(imports.use(p.type()) + (m.varargs() && i == m.params().size() - 1 ? "... " : " ") + p.name());
        }
        var list = "(" + String.join(", ", params) + ")";
        if (m.kind() == MethodKind.CONSTRUCTOR) return out + "    public " + d.name() + list + " {}\n";
        out.append("    ").append(marks(m));
        var body = m.kind() == MethodKind.GLUE ? " { " + imports.body(m.body()) + " }\n" : ";\n";
        var access = d.isInterface() ? m.kind() == MethodKind.GLUE ? "default " : "" : m.isPrivate() ? "private " : "public ";
        var flags = (m.isStatic() ? "static " : "") + (d.isInterface() || m.kind() == MethodKind.GLUE ? "" : "native ");
        var vars = typeVars(m.typeVars());
        return out + access + flags + vars + (vars.isEmpty() ? "" : " ") + imports.use(m.returns()) + " " + m.name() + list + body;
    }

    String marks(JMethod m) {
        var out = new StringBuilder();
        if (m.script() != null) return "@" + use("org.teavm.jso.JSBody") + "(params = " + m.params().stream().map(p -> TypePrinter.quote(p.name())).collect(joining(", ", "{", "}")) + ", script = " + TypePrinter.quote(m.script()) + ") ";
        if (m.topLevel()) out.append("@").append(use("org.teavm.jso.JSTopLevel")).append(" ");
        if (m.kind() == MethodKind.GET || m.kind() == MethodKind.SET) out.append("@").append(use("org.teavm.jso.JSProperty")).append("(").append(TypePrinter.quote(m.jsName())).append(") ");
        else if (m.kind() == MethodKind.CALL && !m.jsName().equals(m.name())) out.append("@").append(use("org.teavm.jso.JSMethod")).append("(").append(TypePrinter.quote(m.jsName())).append(") ");
        return out.toString();
    }

    String constants() {
        return "    private " + d.name() + "() {}\n\n    public static final " + imports.use(d.constantType()) + "\n"
                + d.constants().stream().map(c -> "        " + c.name() + " = " + c.value()).collect(joining(",\n")) + ";\n";
    }
}
