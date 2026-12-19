package teavmfans.ts2jso.check;

import module java.base;
import com.fasterxml.jackson.databind.JsonNode;
import teavmfans.ts2jso.binding.*;

/** Cloudflare's runtime as a test runner: {@code workerd test}. */
final class Workerd extends TestRuntime {
    Workerd(BindingConfig config, Path folder) { super(config, folder); }

    @Override
    JsonNode run(String questions, boolean tests) throws IOException, InterruptedException {
        var exe = binary("@cloudflare/" + platform("workerd-windows-64", "workerd-darwin-64", "workerd-darwin-arm64", "workerd-linux-64", "workerd-linux-arm64"), config.runtimeVersion(), "workerd");
        if (!tests) Files.writeString(folder.resolve("tests.js"), "export const run = null;\n");
        Files.writeString(folder.resolve("harness.js"), harness("harness-workerd.js.txt", questions));
        Files.writeString(folder.resolve("config.capnp"), resource("workerd.capnp.txt").replace("@date@", config.compatibilityDate())
                .replace("@flags@", config.compatibilityFlags().stream().map(f -> "\"" + f + "\"").collect(Collectors.joining(", "))));
        Files.createDirectories(folder.resolve("storage"));
        return answer("workerd", List.of(exe.toString(), "test", "--verbose", "config.capnp"));
    }
}
