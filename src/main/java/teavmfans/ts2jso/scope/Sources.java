package teavmfans.ts2jso.scope;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.lower.AstMap;
import teavmfans.ts2jso.parse.DtsParser;

/** The declaration files of a package, from its main one on: each is a module with a name of its own, {@code @0} the main one. */
final class Sources {
    final String npm;
    /** Modules of other packages that are read as if they were files of this one. */
    final Map<String, Path> inline;
    final List<Path> paths = new ArrayList<>();
    final List<Library> files = new ArrayList<>();
    /** The declarations as they are written, for a package that has one file. */
    List<TsDecl> only;

    Sources(String npm, Path main, Map<String, Path> inline) throws IOException {
        this.npm = npm;
        this.inline = inline;
        key(main.toAbsolutePath().normalize());
        for (var i = 0; i < paths.size(); i++) read(paths.get(i));
    }

    String key(Path file) {
        if (!paths.contains(file)) paths.add(file);
        return "@" + paths.indexOf(file);
    }

    void read(Path file) throws IOException {
        var parsed = DtsParser.parse(file);
        if (!parsed.diagnostics().isEmpty()) {
            var d = parsed.diagnostics().getFirst();
            throw new IllegalArgumentException(npm + ": " + file.getFileName() + " does not parse: line " + d.line() + ": " + d.message());
        }
        only = parsed.decls();
        var imports = new TreeMap<String, TsDecl>();
        var decls = parsed.decls().stream().map(d -> AstMap.decl(linked(d, file), t -> plain(t, file, imports))).collect(Collectors.toCollection(ArrayList::new));
        decls.addAll(imports.values());
        files.add(new Library(key(file), "", "", true, decls));
    }

    TsDecl linked(TsDecl d, Path file) {
        return switch (d) {
            case DImport i -> new DImport(i.doc(), i.mods(), i.line(), i.name(), i.typeOnly(), i.namespaceName(), i.named(), module(file, i.module()));
            case DExport e when e.from() != null -> new DExport(e.doc(), e.mods(), e.line(), e.name(), e.typeOnly(), e.specs(), module(file, e.from()));
            case DExportStar s -> new DExportStar(s.doc(), s.mods(), s.line(), s.name(), module(file, s.from()));
            default -> d;
        };
    }

    /** {@code import("./a.js").B} as a name that an import at the top of the file explains. */
    TsType plain(TsType t, Path file, Map<String, TsDecl> imports) {
        var inner = AstMap.children(t, x -> plain(x, file, imports));
        if (!(inner instanceof TImportType i) || i.qualifier() == null) return inner;
        var module = module(file, i.module());
        var alias = "import$" + module;
        imports.put(alias, new DImport("", Set.of(), 0, null, true, alias, List.of(), module));
        return i.typeof() ? new TQuery(alias + "." + i.qualifier(), i.args()) : new TRef(alias + "." + i.qualifier(), i.args());
    }

    String module(Path file, String name) {
        var other = inline.containsKey(name) ? inline.get(name) : name.startsWith(".") ? resolve(file, name) : null;
        return other == null ? name : key(other.toAbsolutePath().normalize());
    }

    Path resolve(Path file, String name) {
        var s = file.resolveSibling(name).normalize().toString();
        return Stream.of(s.replaceFirst("(?<!\\.d)\\.([cm]?)[jt]sx?$", ".d.$1ts"), s + ".d.ts", s + ".d.mts", s + ".d.cts", s + "/index.d.ts")
                .filter(p -> p.matches(".*\\.d\\.[cm]?ts")).map(Path::of).filter(Files::isRegularFile).findFirst()
                .orElseThrow(() -> new IllegalArgumentException(npm + ": " + file.getFileName() + " imports " + name + ", and there is no such declaration file"));
    }
}
