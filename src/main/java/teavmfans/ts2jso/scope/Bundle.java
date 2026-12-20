package teavmfans.ts2jso.scope;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.ast.Modifier;

/**
 * A package that has its declarations in several files, as if it had written them in one: what its main file hands out and everything
 * that needs, each under one name, with one export list at the end.
 */
public final class Bundle {
    final Program program;
    final Scope main;
    /** What stays, first what the package hands out, each with the namespace it goes into: {@code export * as ns from "./a.js"}. */
    final Map<Symbol, String> kept = new LinkedHashMap<>();
    final List<TsDecl> out = new ArrayList<>();

    Bundle(List<Library> files) {
        this.program = Program.of(files);
        this.main = program.modules.get("@0");
    }

    /** @param inline modules of other packages to take in, by name, because classes of this one are built on theirs */
    public static List<TsDecl> read(String npm, Path main, Map<String, Path> inline) throws IOException {
        var sources = new Sources(npm, main, inline);
        return sources.files.size() == 1 ? sources.only : new Bundle(sources.files).run();
    }

    List<TsDecl> run() {
        var exports = exports();
        var references = new References(program);
        var open = new ArrayDeque<>(kept.keySet());
        additions().forEach(a -> a.symbols.values().forEach(s -> references.of(s).forEach(o -> { if (kept.putIfAbsent(o, "") == null) open.add(o); })));
        while (!open.isEmpty()) references.of(open.poll()).forEach(o -> { if (kept.putIfAbsent(o, "") == null) open.add(o); });
        var names = new Renames(program, kept, additions());
        out.addAll(0, names.imports());
        var namespaces = new LinkedHashMap<String, List<TsDecl>>();
        kept.forEach((s, ns) -> (ns.isEmpty() ? out : namespaces.computeIfAbsent(ns, _ -> new ArrayList<>())).addAll(names.decls(s)));
        namespaces.forEach((ns, body) -> out.add(new DNamespace("", Set.of(), 0, names.namespace(ns), body)));
        for (var a : additions()) out.add(a.isGlobal() ? new DGlobal("", Set.of(), 0, null, names.all(a)) : new DModule("", Set.of(), 0, a.module(), names.all(a)));
        var list = exports.entrySet().stream().map(e -> new ImportSpec(names.of(e.getValue().symbol()), e.getKey(), e.getValue().typeOnly())).collect(Collectors.toCollection(ArrayList::new));
        namespaces.keySet().forEach(ns -> list.add(new ImportSpec(names.namespace(ns), ns, false)));
        out.add(main.exportAssign == null ? new DExport("", Set.of(), 0, null, false, list, null) : new DExportAssign("", Set.of(), 0, names.of(main.resolve(main.exportAssign)), false));
        return out;
    }

    /** The declarations the main file hands out, by the name it gives them; what it passes on from other packages goes to the output at once. */
    SequencedMap<String, Exported> exports() {
        var found = new LinkedHashMap<String, Exported>();
        var whole = new LinkedHashMap<String, Scope>();
        var unread = new TreeSet<String>();
        if (main.exportAssign != null) Stream.ofNullable(main.resolve(main.exportAssign)).forEach(s -> kept.put(s, ""));
        for (var name : Exported.names(main, new HashSet<>(), unread)) switch (Exported.of(main, name)) {
            case null -> {}
            case Exported e when e.symbol() != null -> found.put(name, e);
            case Exported e when e.whole() != null -> whole.put(name, e.whole());
            case Exported e when e.name() == null -> out.add(new DExportStar("", Set.of(), 0, name, e.module()));
            case Exported e -> out.add(new DExport("", Set.of(), 0, null, e.typeOnly(), List.of(new ImportSpec(e.name(), name, false)), e.module()));
        }
        unread.forEach(m -> out.add(new DExportStar("", Set.of(), 0, null, m)));
        found.values().forEach(e -> kept.put(e.symbol(), ""));
        whole.forEach((name, s) -> Exported.names(s, new HashSet<>(), new HashSet<>()).stream().map(n -> Exported.of(s, n)).filter(e -> e != null && e.symbol() != null).forEach(e -> kept.putIfAbsent(e.symbol(), name)));
        return found;
    }

    /** {@code declare global} and {@code declare module "other"} of all the files. */
    List<Scope> additions() {
        return Stream.concat(program.units.stream().map(Program.Unit::global), program.modules.values().stream().filter(m -> !m.isMain())).filter(s -> !s.symbols.isEmpty()).toList();
    }
}
