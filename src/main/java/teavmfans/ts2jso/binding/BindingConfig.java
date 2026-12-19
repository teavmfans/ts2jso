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
    String group = "io.github.teavmfans";
    String artifact;
    String description;
    /** The AI step: auto (only when the binding is not clean), never, or always. */
    String curation = "auto";
    /** Reasons for a simplified or skipped declaration that were looked at for this library and are fine, beside {@link #ALWAYS_ALLOWED}. */
    List<String> allowed = List.of();
    /** What to start for the AI step with the runner "command"; {prompt} is the prompt file. */
    List<String> curationCommand = List.of();
    /** Where the tests run: workerd or none. */
    String runtime = "none";
    String runtimeVersion;
    String compatibilityDate;
    List<String> compatibilityFlags = List.of();
    /** Names the test runtime lacks although the real service has them; not asked for. */
    List<String> notInTestRuntime = List.of();

    /** Settled once for every library: the generator's answer to these is the intended one. */
    static final Set<String> ALWAYS_ALLOWED = Set.of("union-no-test", "union-in-type-argument", "union-in-callback", "undefined-in-callback", "rest-in-callback", "handler-object",
            "class-value", "null-parameter", "parameter-widened", "tuple", "never", "symbol-member", "private", "protected", "absent-at-runtime");

    public boolean allows(String reason) { return ALWAYS_ALLOWED.contains(reason) || allowed.contains(reason); }
}
