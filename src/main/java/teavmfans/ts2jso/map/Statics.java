package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.lower.*;
import teavmfans.ts2jso.model.*;
import teavmfans.ts2jso.report.Report;
import teavmfans.ts2jso.scope.*;

/** Functions and variables that belong to no class: one Java class per scope, {@code Globals} for the global one. */
final class Statics {
    final DeclMap map;
    final Lowering x;
    final Report report;
    final Decls decls;

    Statics(DeclMap map) {
        this.map = map;
        this.x = map.x;
        this.report = map.report;
        this.decls = map.decls;
    }

    void run(Scope s) {
        var all = s.symbols().stream().filter(this::hasValues).toList();
        all.stream().filter(v -> !s.hasAtRuntime(v.name())).forEach(v -> report.skip(v.id(), "not-exported", null, null));
        var values = all.stream().filter(v -> s.hasAtRuntime(v.name())).toList();
        if (values.isEmpty()) return;
        if (s.isModule() && s.module().contains("*")) { values.forEach(v -> report.skip(v.id(), "wildcard-module", null, null)); return; }
        var top = s.jsPath().isEmpty();
        var name = s.module() != null && top ? Names.cap(s.module()) : s.isGlobal() ? "Globals" : Names.type(Names.capital(Names.last(s)));
        var d = new JDecl().id(s.isGlobal() ? "(globals)" : s.isMain() ? s.path() + "(module)" : s.path() + " (functions)").kind(DeclKind.STATICS).isAbstract(true).pkg(top ? s.root() : Names.pkg(s.outer())).module(s.module());
        if (!top) d.jsName(s.jsPath().substring(0, s.jsPath().length() - 1));
        var absent = decls.rules.skipScope(d.id());
        if (absent != null) { values.forEach(v -> report.skip(v.id(), absent, null, null)); return; }
        decls.register(d.name(decls.isTaken(d.pkg(), name) ? name + "Statics" : name), null);
        var members = new MemberMap(map, d, new Place(d.pkg(), s.isGlobal() ? "" : name, Map.of(), null));
        var target = top ? Glue.Target.TOP : Glue.Target.CLASS;
        for (var v : values) {
            var js = s.shownName(v.name());
            if (!js.equals(s.exportName(v.name()))) members.jsNames.put(js, s.exportName(v.name()));
            var functions = v.all(DFunction.class);
            if (!functions.isEmpty()) members.methods.overloads(js, functions.stream().map(f -> new Methods.Sig(f.sig(), f.doc(), true)).toList(), target);
            else members.property(js, List.of(property(v.first(DVar.class), js)), target);
        }
    }

    boolean hasValues(Symbol v) {
        return v.has(DFunction.class) || v.has(DVar.class) && !isConstructor(v.first(DVar.class).type());
    }

    static TsMember property(DVar v, String js) { return new MProperty(v.doc(), Set.of(Modifier.READONLY), js, NameKind.IDENT, false, v.type()); }

    static boolean isConstructor(TsType t) { return t instanceof TObject o && o.members().stream().anyMatch(MConstruct.class::isInstance); }
}
