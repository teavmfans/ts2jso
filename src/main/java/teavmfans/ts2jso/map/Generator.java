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
    final Program program;
    final Lowering x;
    final Report report = new Report();
    final DeclMap map;

    public Generator(String root, List<TsDecl> declarations, Rules rules) {
        this.program = Program.of(declarations);
        this.x = new Lowering(program, rules.kept());
        this.map = new DeclMap(root, x, rules, report);
    }

    public Report report() { return report; }
    public Program program() { return program; }

    public List<JDecl> run() {
        var scopes = program.scopes();
        for (var s : scopes) for (var sym : s.symbols()) if (!skipped(sym)) declare(sym);
        map.decls.fillAll();
        scopes.forEach(new Statics(map)::run);
        map.decls.fillAll();
        functions();
        for (var l : report.lines()) if (!l.reasons().isEmpty()) l.accepted(map.decls.rules.accepted(l.id()));
        return map.decls.byName.values().stream().sorted(Comparator.comparing(JDecl::fullName)).toList();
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
                    made[0] = map.decls.types.unions.type(x.norm(Ts.ref(s.id())), new Place(map.decls.pkg(s.scope()), Names.type(s.name()), vars, null));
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
    void functions() {
        if (map.decls.passedFunctors.isEmpty()) return;
        var d = new JDecl().id("(functions)").kind(DeclKind.STATICS).isAbstract(true).pkg(map.decls.root).name("Functions").doc("/** Java callbacks as JavaScript functions. */");
        map.decls.register(d, null);
        for (var name : map.decls.passedFunctors) {
            var f = map.decls.byName.get(name);
            var type = JType.of(name, f.typeVars().stream().map(_ -> JType.ANY_ARG).toList());
            d.methods().add(new JMethod().kind(MethodKind.CALL).name("of").jsName("of").isStatic(true).returns(JType.JS).params(List.of(JParam.of("f", type))).script("return f;"));
        }
    }

    public static String api(List<JDecl> decls) {
        var out = new TreeSet<String>();
        for (var d : decls) {
            var owner = d.fullName();
            out.add(owner + " " + d.kind().name().toLowerCase() + Stream.concat(Stream.ofNullable(d.superClass()), d.interfaces().stream()).map(JType::shortText).collect(Collectors.joining(", ", " : ", "")).replaceAll(" : $", ""));
            d.methods().stream().filter(m -> !m.isPrivate()).forEach(m -> out.add(m.apiText(owner)));
            d.cases().forEach(c -> out.add(owner + "." + c.name() + "(" + c.type().shortText() + ")"));
            d.constants().forEach(c -> out.add(owner + "." + c.name() + " = " + c.value()));
        }
        return String.join("\n", out) + "\n";
    }
}
