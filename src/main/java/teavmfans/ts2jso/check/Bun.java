package teavmfans.ts2jso.check;

import module java.base;
import com.fasterxml.jackson.databind.JsonNode;
import teavmfans.ts2jso.binding.*;

/** An ordinary npm library in bun, by exact version, with happy-dom as the browser when the library needs a document. */
final class Bun extends TestRuntime {
    final List<NpmPackage> packages;

    Bun(BindingConfig config, Path folder, List<NpmPackage> packages) {
        super(config, folder);
        this.packages = packages;
    }

    @Override
    JsonNode run(String questions, boolean tests) throws IOException, InterruptedException {
        var exe = binary("@oven/" + platform("bun-windows-x64", "bun-darwin-x64", "bun-darwin-aarch64", "bun-linux-x64", "bun-linux-aarch64"), config.runtimeVersion(), "bun").toString();
        if (!tests) Files.writeString(folder.resolve("tests.js"), "export const run = null;\n");
        for (var p : packages) {
            var from = Npm.get(p.npm(), p.version(), null).folder();
            for (var need : Npm.dependencies(from).entrySet()) if (packages.stream().noneMatch(q -> q.npm().equals(need.getKey())))
                throw new IOException(p.npm() + " needs " + need.getKey() + " " + need.getValue() + " when it runs, which has no binding: name it with its exact version under npmDependencies in binding.toml");
            copy(from, folder.resolve("node_modules").resolve(p.npm()));
        }
        Files.writeString(folder.resolve("package.json"), "{\"type\": \"module\", \"private\": true}\n");
        Files.writeString(folder.resolve("harness.js"), harness("harness-bun.js.txt", questions).replace("@dom@", config.happyDomVersion() == null ? "null" : Json.line(happyDom(exe).toUri().toString())));
        return answer("bun", List.of(exe, "run", "harness.js"));
    }

    /** happy-dom stands on other packages, so bun installs it, once for each version, and without running anyone's install scripts. */
    Path happyDom(String exe) throws IOException, InterruptedException {
        var home = Npm.CACHE.resolve("happy-dom-" + config.happyDomVersion() + "-installed");
        var main = home.resolve("node_modules/happy-dom/lib/index.js");
        if (Files.exists(main)) return main;
        Files.createDirectories(home);
        Files.writeString(home.resolve("package.json"), "{\"private\": true, \"dependencies\": {\"happy-dom\": \"" + config.happyDomVersion() + "\"}}\n");
        var log = run("install", home, List.of(exe, "install", "--ignore-scripts"));
        if (!Files.exists(main)) throw new IOException("happy-dom " + config.happyDomVersion() + " could not be installed:\n" + Files.readString(log));
        return main;
    }

    static void copy(Path from, Path to) throws IOException {
        if (Files.exists(to)) return;
        try (var s = Files.walk(from)) {
            for (var f : s.toList()) {
                var target = to.resolve(from.relativize(f).toString());
                if (Files.isDirectory(f)) Files.createDirectories(target); else Files.copy(f, target);
            }
        }
    }
}
