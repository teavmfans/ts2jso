package teavmfans.ts2jso.scope;

import module java.base;
import teavmfans.ts2jso.ast.*;

/**
 * One npm package in a run: its declarations and the Java package they go to. Not a @Data class, because DataHelper has no lists of syntax nodes.
 *
 * @param npm null for declarations that come from no package, as in tests
 * @param binding the binding it belongs to; packages that import each other share one
 * @param own false for a package of another binding: it is read, not written
 */
public record Library(String npm, String root, String binding, boolean own, List<TsDecl> decls) {
    /** Declarations that come from no package. */
    public static Library of(String root, List<TsDecl> decls) { return new Library(null, root, "", true, decls); }

    /** A file with an import or an export at its top level declares one module; any other adds to the global scope. */
    public boolean isModule() { return npm != null && decls.stream().anyMatch(Library::makesModule); }

    /** What the ids of the package's own module begin with. */
    public String prefix() { return isModule() ? npm + "#" : ""; }

    static boolean makesModule(TsDecl d) {
        return d instanceof DImport || d instanceof DExport || d instanceof DExportAssign || d instanceof DExportStar || d.mods().contains(teavmfans.ts2jso.ast.Modifier.EXPORT);
    }

    /** The modules it imports from or passes on, by name. */
    public Set<String> imports() {
        var out = new TreeSet<String>();
        for (var d : decls) switch (d) {
            case DImport i -> out.add(i.module());
            case DExport e when e.from() != null -> out.add(e.from());
            case DExportStar s -> out.add(s.from());
            default -> {}
        }
        return out;
    }
}
