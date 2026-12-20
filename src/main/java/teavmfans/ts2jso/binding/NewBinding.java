package teavmfans.ts2jso.binding;

import module java.base;
import teavmfans.ts2jso.scope.*;

/** What a new binding project starts with. */
public final class NewBinding {
    final Path dir;

    public NewBinding(Path dir) { this.dir = dir; }

    public static String toml(NpmPackage first, List<NpmPackage> together, Map<String, String> npmDependencies) {
        var out = new StringBuilder("# The TypeScript declarations of " + first.npm() + " as TeaVM bindings.\n" + lines(first)
                + "artifact = \"teavmfans-ts-" + Npm.part(first.npm()) + "\"\n\n# The AI step runs only when something is open (auto), never, or on request.\ncuration = \"auto\"\nallowed = []\n\n"
                + "# Where the checks run: bun, by exact version, with the real library.\nruntime = \"bun\"\nruntimeVersion = \"1.5.0\"\n\n# The same tests once more with TeaVM's WebAssembly backend.\nwebassembly = true\n");
        if (!npmDependencies.isEmpty()) out.append("\n# What the library needs when it runs and has no binding.\nnpmDependencies = { " + npmDependencies.entrySet().stream().map(e -> "\"" + e.getKey() + "\" = \"" + e.getValue() + "\"").collect(Collectors.joining(", ")) + " }\n");
        for (var t : together) out.append("\n# Imports this package and is imported by it.\n[[together]]\n").append(lines(t));
        return out.toString();
    }

    static String lines(NpmPackage p) { return "npm = \"" + p.npm() + "\"\nversion = \"" + p.version() + "\"\ntypes = \"" + p.types() + "\"\npackage = \"" + p.pkg() + "\"\n"; }

    /** The modules the declarations import, each with what there is for it. */
    public SortedMap<String, String> imports() throws IOException {
        var b = new Binding(dir);
        var out = new TreeMap<String, String>();
        for (var p : b.config().packages()) {
            var decls = Bundle.read(p.npm(), Npm.get(p.npm(), p.version(), null).folder().resolve(p.types()), Map.of());
            for (var module : Library.of(null, decls).imports()) out.put(module, where(b, Npm.packageOf(module)));
        }
        return out;
    }

    /** The npm packages that the library, or one of these, needs when it runs and that have no binding beside the new one; each in its latest version. */
    public SortedMap<String, String> withoutBinding() throws IOException {
        var b = new Binding(dir);
        var out = new TreeMap<String, String>();
        var open = new ArrayDeque<>(b.config().packages());
        while (!open.isEmpty()) {
            var p = open.pop();
            for (var name : Npm.dependencies(Npm.get(p.npm(), p.version(), null).folder()).keySet()) {
                if (out.containsKey(name) || !where(b, name).startsWith("has no binding")) continue;
                var found = new NpmPackage().npm(name).version(Npm.latest(name));
                out.put(name, found.version());
                open.push(found);
            }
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
