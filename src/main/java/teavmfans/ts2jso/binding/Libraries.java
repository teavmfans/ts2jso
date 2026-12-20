package teavmfans.ts2jso.binding;

import module java.base;
import teavmfans.ts2jso.ast.TsDecl;
import teavmfans.ts2jso.parse.DtsParser;
import teavmfans.ts2jso.patch.*;
import teavmfans.ts2jso.scope.*;

/** Reads a binding's packages and, before them, every package they import that has a binding in a folder beside this one. */
final class Libraries {
    /** @param direct the bindings its declarations import from */
    record Loaded(Binding binding, List<Library> libraries, Patcher patcher, List<String> unmatched, Map<String, String> integrity, Collection<Binding> direct) {}

    final Binding own;
    final boolean withAbsent;
    final Map<String, Binding> beside = new TreeMap<>();
    /** By folder, what others stand on first. */
    final Map<Path, Loaded> all = new LinkedHashMap<>();
    final Deque<Path> open = new ArrayDeque<>();

    Libraries(Binding own, boolean withAbsent) throws IOException {
        this.own = own;
        this.withAbsent = withAbsent;
        try (var s = Files.list(own.dir().getParent())) {
            for (var d : s.filter(d -> Files.exists(d.resolve("binding.toml"))).sorted().toList()) {
                var b = d.equals(own.dir()) ? own : new Binding(d);
                b.config().packages().forEach(p -> beside.put(p.npm(), b));
            }
        }
        load(own);
    }

    Loaded own() { return all.get(own.dir()); }
    List<Loaded> others() { return all.values().stream().filter(l -> l.binding != own).toList(); }
    List<Library> libraries() { return all.values().stream().flatMap(l -> l.libraries.stream()).toList(); }

    Loaded load(Binding b) throws IOException {
        if (all.containsKey(b.dir())) return all.get(b.dir());
        if (open.contains(b.dir())) throw new IllegalArgumentException(b.config().npm() + " and " + open.stream().map(p -> p.getFileName().toString()).toList() + " import each other: give them one binding (together in binding.toml)");
        open.push(b.dir());
        var read = new ArrayList<Library>();
        var integrity = new LinkedHashMap<String, String>();
        var unmatched = new ArrayList<String>();
        var inline = inline(b, integrity);
        for (var p : b.config().packages()) {
            var pack = Npm.get(p.npm(), p.version(), b.knownIntegrity(p));
            integrity.put(p.npm(), pack.integrity());
            var decls = Bundle.read(p.npm(), pack.folder().resolve(p.types()), inline);
            read.add(library(b, p, read.isEmpty() ? overridden(b, decls, unmatched) : decls));
        }
        var patcher = PatchLoader.load(b.dir().resolve("patch"), b.dir().resolve("target/patch-classes"), new Ids(read));
        if (Files.exists(b.absentFile()) && (withAbsent || b != own))
            patcher.rules().absent(Files.readAllLines(b.absentFile()).stream().filter(l -> !l.isBlank() && !l.startsWith("#")).map(patcher.ids()::full).toList());
        var libraries = IntStream.range(0, read.size()).mapToObj(i -> library(b, b.config().packages().get(i), patcher.parsed(read.get(i).decls()))).toList();
        var direct = new LinkedHashMap<Path, Binding>();
        for (var module : libraries.stream().flatMap(l -> l.imports().stream()).distinct().toList()) {
            var other = beside.get(Npm.packageOf(module));
            if (other != null && other != b) direct.put(other.dir(), load(other).binding);
        }
        open.pop();
        var out = new Loaded(b, libraries, patcher, unmatched, integrity, direct.values());
        all.put(b.dir(), out);
        return out;
    }

    /** The declaration files of the modules a binding takes in from packages that have no binding. */
    static Map<String, Path> inline(Binding b, Map<String, String> integrity) throws IOException {
        var out = new TreeMap<String, Path>();
        for (var p : b.config().inlined()) {
            var pack = Npm.get(p.npm(), p.version(), b.knownIntegrity(p));
            integrity.put(p.npm(), pack.integrity());
            for (var m : b.config().inline()) if (Npm.packageOf(m).equals(p.npm())) out.put(m, pack.folder().resolve(Npm.types(pack.folder(), m.equals(p.npm()) ? "." : "." + m.substring(p.npm().length()))));
        }
        return out;
    }

    Library library(Binding b, NpmPackage p, List<TsDecl> decls) { return new Library(p.npm(), p.pkg(), b.config().npm(), b == own, decls); }

    static List<TsDecl> read(Path file, String name) throws IOException {
        var parsed = DtsParser.parse(file);
        if (parsed.diagnostics().isEmpty()) return parsed.decls();
        var d = parsed.diagnostics().getFirst();
        throw new IllegalArgumentException(name + ": " + file.getFileName() + " does not parse: line " + d.line() + ": " + d.message());
    }

    static List<TsDecl> overridden(Binding b, List<TsDecl> own, List<String> unmatched) throws IOException {
        var file = b.dir().resolve("patch/overrides.d.ts");
        return Files.exists(file) ? Overrides.apply(own, read(file, "patch"), unmatched) : own;
    }
}
