package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.ast.TsDecl;
import teavmfans.ts2jso.lower.*;
import teavmfans.ts2jso.model.*;
import teavmfans.ts2jso.patch.Rules;
import teavmfans.ts2jso.report.Report;
import teavmfans.ts2jso.scope.*;

/** From a library's TypeScript declarations to its Java types. */
public final class Generator {
    /** For a Java lambda, not for a function that came from JavaScript: its default parameters need undefined. One wrapper for each, so that a listener can be taken away again. */
    static final String FILL = "if (!f) return f; if (!f.$filled) f.$filled = function() { var a = []; for (var i = 0; i < %d || i < arguments.length; i++) a.push(arguments[i] === undefined ? null : arguments[i]); return f.apply(this, a); }; return f.$filled;";

    final Program program;
    final Lowering x;
    final Ids ids;
    final Report report;
    final DeclMap map;

    /** One library that comes from no package. */
    public Generator(String root, List<TsDecl> declarations, Rules rules) { this(List.of(Library.of(root, declarations)), rules); }

    /** @param libraries in the order to make them in: what others import comes first, the packages the run is for last */
    public Generator(List<Library> libraries, Rules rules) {
        this.program = Program.of(libraries);
        this.x = new Lowering(program, rules.kept());
        this.ids = new Ids(own());
        this.report = new Report(ids);
        this.map = new DeclMap(x, rules, report);
    }

    public Report report() { return report; }
    public Program program() { return program; }
    List<Library> own() { return program.libraries().stream().filter(Library::own).toList(); }

    /** The Java types of the packages the run is for. */
    public List<JDecl> run() {
        for (var group : program.libraries().stream().collect(Collectors.groupingBy(Library::binding, LinkedHashMap::new, Collectors.toList())).values()) run(group);
        for (var l : report.lines()) if (!l.reasons().isEmpty()) l.accepted(map.decls.rules.accepted(ids.full(l.id())));
        return own().stream().flatMap(l -> decls(l).stream()).sorted(Comparator.comparing(JDecl::fullName)).toList();
    }

    public List<JDecl> decls(Library lib) {
        return map.decls.byName.values().stream().filter(d -> map.decls.library(d.pkg()) == lib).sorted(Comparator.comparing(JDecl::fullName)).toList();
    }

    /** The packages of one binding. Those of another binding are made as that binding makes them, so that every name is the one it has there. */
    void run(List<Library> group) {
        map.decls.current = group.getFirst();
        report.muted(!group.getFirst().own());
        var scopes = group.stream().flatMap(l -> program.scopes(l).stream()).toList();
        for (var s : scopes) for (var sym : s.symbols()) if (!skipped(sym)) declare(sym);
        map.decls.fillAll();
        scopes.forEach(new Statics(map)::run);
        map.decls.fillAll();
        group.forEach(this::functions);
    }

    boolean skipped(Symbol s) {
        var why = map.decls.rules.skipType(s.id());
        if (why != null) report.skip(s.id(), why, null, null);
        return why != null;
    }

    void declare(Symbol s) {
        switch (x.kind(s)) {
            case CLASS, INTERFACE, FUNCTOR, LITERALS, ENUM -> map.decls.of(s);
            case UNION -> {
                var vars = new HashMap<String, String>();
                var made = new JType[1];
                var alias = s.first(teavmfans.ts2jso.ast.DTypeAlias.class);
                var notes = x.collecting(() -> {
                    made[0] = map.decls.types.unions.type(x.norm(Ts.ref(s.id())), new Place(Names.pkg(s.scope()), Names.type(s.scope().shownName(s.name())), vars, null));
                    if (made[0] == null) x.note("union-no-test");
                });
                report.add(s.id(), notes, Ts.text(alias.type()), made[0] == null ? List.of() : List.of(made[0].name()), alias.line());
            }
            case INLINE -> {
                var alias = s.first(teavmfans.ts2jso.ast.DTypeAlias.class);
                if (alias != null) report.add(s.id(), x.collecting(() -> x.head(alias.type())), Ts.text(alias.type()), List.of(), alias.line());
            }
            default -> {}
        }
    }

    /** TeaVM turns a lambda into a function only where the parameter has the lambda's own type, so each such type gets its conversion here. */
    void functions(Library lib) {
        var passed = new TreeSet<>(map.decls.passedFunctors.getOrDefault(lib.root(), new TreeSet<>()));
        map.decls.byName.values().stream().filter(d -> d.kind() == DeclKind.FUNCTOR && map.decls.library(d.pkg()) == lib).forEach(d -> passed.add(d.fullName()));
        if (passed.isEmpty()) return;
        var d = new JDecl().id(lib.prefix() + "(functions)").kind(DeclKind.STATICS).isAbstract(true).pkg(lib.root()).name("Functions").doc("/** Java callbacks as JavaScript functions. */");
        map.decls.register(d, null);
        for (var name : passed) {
            var f = map.decls.byName.get(name);
            if (map.decls.library(f.pkg()) == lib) f.converter(d.fullName());
            var type = JType.of(name, f.typeVars().stream().map(_ -> JType.ANY_ARG).toList());
            var params = List.of(JParam.of("f", type));
            if (f.fillsUpTo() == null) d.methods().add(new JMethod().kind(MethodKind.CALL).name("of").jsName("of").isStatic(true).returns(JType.JS_FUNCTION).params(params).script("return f;"));
            else {
                d.methods().add(new JMethod().kind(MethodKind.CALL).name("filled").jsName("filled").isStatic(true).isPrivate(true).returns(JType.JS_FUNCTION).params(params).script(FILL.formatted(f.fillsUpTo())));
                d.methods().add(new JMethod().kind(MethodKind.GLUE).name("of").isStatic(true).returns(JType.JS_FUNCTION).params(params).body("return " + Unions.IS + ".function(f) ? " + Read.JS + ".orNull(f) : filled(f);"));
            }
        }
    }

    public static String api(List<JDecl> decls) {
        var out = new TreeSet<String>();
        for (var d : decls) {
            var owner = d.fullName();
            out.add(owner + " " + d.kind().name().toLowerCase() + Stream.concat(Stream.ofNullable(d.superClass()), d.interfaces().stream()).map(JType::shortText).collect(Collectors.joining(", ", " : ", "")).replaceAll(" : $", ""));
            d.methods().stream().filter(m -> !m.isPrivate()).forEach(m -> out.add(m.apiText(owner)));
            d.cases().forEach(c -> out.add(owner + "." + c.name() + "(" + c.type().shortText() + ")"));
            if (d.converter() != null) out.add(owner + ".js(" + d.type().shortText() + "): JSFunction static");
            d.constants().forEach(c -> out.add(owner + "." + c.name() + " = " + c.value()));
        }
        return String.join("\n", out) + "\n";
    }
}
