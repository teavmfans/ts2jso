package teavmfans.ts2jso.check;

import module java.base;
import com.fasterxml.jackson.databind.JsonNode;
import teavmfans.ts2jso.binding.*;

/** Cloudflare's runtime as a test runner: {@code workerd test}. */
final class Workerd {
    final BindingConfig config;
    final Path folder;

    Workerd(BindingConfig config, Path folder) {
        this.config = config;
        this.folder = folder;
    }

    static Path binary(String version) throws IOException {
        var os = System.getProperty("os.name").toLowerCase();
        var arm = System.getProperty("os.arch").equals("aarch64");
        var name = os.contains("win") ? "workerd-windows-64" : os.contains("mac") ? arm ? "workerd-darwin-arm64" : "workerd-darwin-64" : arm ? "workerd-linux-arm64" : "workerd-linux-64";
        var exe = Npm.get("@cloudflare/" + name, version, null).folder().resolve("bin").resolve(os.contains("win") ? "workerd.exe" : "workerd");
        exe.toFile().setExecutable(true);
        return exe;
    }

    static String resource(String name) throws IOException {
        try (var in = Workerd.class.getResourceAsStream("/teavmfans/ts2jso/" + name)) { return new String(in.readAllBytes(), StandardCharsets.UTF_8); }
    }

    /** Runs the conformance questions, and the tests when tests.js is there. */
    JsonNode run(String questions, boolean tests) throws IOException, InterruptedException {
        if (!tests) Files.writeString(folder.resolve("tests.js"), "export const run = null;\n");
        Files.writeString(folder.resolve("harness.js"), resource("harness.js.txt").replace("@questions@", questions));
        Files.writeString(folder.resolve("config.capnp"), resource("workerd.capnp.txt").replace("@date@", config.compatibilityDate())
                .replace("@flags@", config.compatibilityFlags().stream().map(f -> "\"" + f + "\"").collect(Collectors.joining(", "))));
        Files.createDirectories(folder.resolve("storage"));
        var log = folder.resolve("workerd.log");
        var p = new ProcessBuilder(binary(config.runtimeVersion()).toString(), "test", "--verbose", "config.capnp").directory(folder.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        if (!p.waitFor(3, TimeUnit.MINUTES)) { p.destroyForcibly(); throw new IOException("workerd did not finish in 3 minutes, see " + log); }
        for (var line : Files.readAllLines(log)) if (line.contains("TS2JSO {")) return Json.tree(line.substring(line.indexOf("TS2JSO {") + 7));
        throw new IOException("workerd gave no answer (exit " + p.exitValue() + "):\n" + Files.readAllLines(log).stream().limit(30).collect(Collectors.joining("\n")));
    }
}
