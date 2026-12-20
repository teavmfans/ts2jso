package teavmfans.ts2jso.binding;

import module java.base;
import com.fasterxml.jackson.annotation.JsonProperty;
import datapotter.datahelper.Data;

/** binding.toml: what a person decides about one library's binding. */
@Data
public final class BindingConfig extends BindingConfig_A {
    /** The npm package and its exact version. */
    String npm;
    String version;
    /** The declaration file inside the package. */
    String types = "index.d.ts";
    @JsonProperty("package") String pkg;
    /** Packages that this one imports and that import it back. Maven knows no circles, so they are in one artifact. */
    List<NpmPackage> together = List.of();
    /** npm packages the library needs when it runs and that have no binding, by exact version. */
    Map<String, String> npmDependencies = Map.of();
    /** Modules of those packages whose declarations are taken into this binding, because the library's own classes are built on them: "lib0/observable". */
    List<String> inline = List.of();
    String group = "io.github.teavmfans";
    String artifact;
    String description;
    /** The AI step: auto (only when the binding is not clean), never, or always. */
    String curation = "auto";
    /** Reasons for a simplified or skipped declaration that were looked at for this library and are fine, beside {@link #ALWAYS_ALLOWED}. */
    List<String> allowed = List.of();
    /** What to start for the AI step with the runner "command"; {prompt} is the prompt file. */
    List<String> curationCommand = List.of();
    /** Where the tests run: workerd, bun or none. */
    String runtime = "none";
    String runtimeVersion;
    /** bun only: the version of happy-dom that plays the browser in the tests; none when the library needs no document. */
    String happyDomVersion;
    /** bun only: run everything a second time with TeaVM's WebAssembly backend. */
    Boolean webassembly = false;
    String compatibilityDate;
    List<String> compatibilityFlags = List.of();
    /** Names the test runtime lacks although the real service has them; not asked for. */
    List<String> notInTestRuntime = List.of();

    /** Settled once for every library: the generator's answer to these is the intended one. */
    static final Set<String> ALWAYS_ALLOWED = Set.of("union-no-test", "union-in-type-argument", "function-in-type-argument", "union-in-callback", "undefined-in-callback", "rest-in-callback", "handler-object",
            "class-value", "not-exported", "nearest-lib-type", "null-parameter", "parameter-widened", "tuple", "never", "symbol-member", "private", "protected", "absent-at-runtime");

    /** The packages of the binding, the one it is called after first. */
    public List<NpmPackage> packages() {
        return Stream.concat(Stream.of(new NpmPackage().npm(npm).version(version).types(types).pkg(pkg)), together.stream()).toList();
    }

    /** Everything the library needs when it runs, itself first. */
    public List<NpmPackage> atRuntime() { return Stream.concat(packages().stream(), npmDependencies.entrySet().stream().map(e -> new NpmPackage().npm(e.getKey()).version(e.getValue()))).toList(); }

    /** The packages {@link #inline} is about, each once. */
    List<NpmPackage> inlined() {
        return inline.stream().map(Npm::packageOf).distinct().map(n -> {
            if (!npmDependencies.containsKey(n)) throw new IllegalArgumentException("inline in binding.toml names a module of " + n + ", which is not under npmDependencies with its version");
            return new NpmPackage().npm(n).version(npmDependencies.get(n));
        }).toList();
    }

    public boolean allows(String reason) { return ALWAYS_ALLOWED.contains(reason) || allowed.contains(reason); }
}
