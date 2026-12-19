package teavmfans.ts2jso.binding;

import module java.base;
import teavmfans.ts2jso.parse.DtsParser;
import teavmfans.ts2jso.scope.Library;

/** What a new binding project starts with. */
public final class NewBinding {
    final Path dir;

    public NewBinding(Path dir) { this.dir = dir; }

    public static String toml(NpmPackage first, List<NpmPackage> together) {
        var out = new StringBuilder("# The TypeScript declarations of " + first.npm() + " as TeaVM bindings.\n" + lines(first)
                + "artifact = \"teavmfans-ts-" + Npm.part(first.npm()) + "\"\n\n# The AI step runs only when something is open (auto), never, or on request.\ncuration = \"auto\"\nallowed = []\n\n"
                + "# Where the checks run: bun, by exact version, with the real library.\nruntime = \"bun\"\nruntimeVersion = \"1.5.0\"\n");
        for (var t : together) out.append("\n# Imports this package and is imported by it.\n[[together]]\n").append(lines(t));
        return out.toString();
    }

    static String lines(NpmPackage p) { return "npm = \"" + p.npm() + "\"\nversion = \"" + p.version() + "\"\ntypes = \"" + p.types() + "\"\npackage = \"" + p.pkg() + "\"\n"; }

    /** The modules the declarations import, each with what there is for it. */
    public SortedMap<String, String> imports() throws IOException {
        var b = new Binding(dir);
        var out = new TreeMap<String, String>();
        for (var p : b.config().packages()) {
            var decls = DtsParser.parse(Npm.get(p.npm(), p.version(), null).folder().resolve(p.types())).decls();
            for (var module : Library.of(null, decls).imports()) out.put(module, where(b, Npm.packageOf(module)));
        }
        return out;
    }

    String where(Binding b, String npm) throws IOException {
        if (b.config().packages().stream().anyMatch(p -> p.npm().equals(npm))) return "in this binding";
        try (var s = Files.list(dir.getParent())) {
            for (var d : s.filter(d -> !d.equals(dir) && Files.exists(d.resolve("binding.toml"))).sorted().toList())
                if (new Binding(d).config().packages().stream().anyMatch(p -> p.npm().equals(npm))) return "has a binding, " + d.getFileName();
        }
        return "has no binding, its types will be plain JavaScript objects; start one with ts2jso init " + npm;
    }
}
