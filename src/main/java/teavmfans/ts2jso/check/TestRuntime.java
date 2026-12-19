package teavmfans.ts2jso.check;

import module java.base;
import com.fasterxml.jackson.databind.JsonNode;
import teavmfans.ts2jso.binding.*;

/** The real runtime of a library. It answers which names exist, and runs the tests when tests.js is in the folder. */
abstract class TestRuntime {
    final BindingConfig config;
    final Path folder;

    TestRuntime(BindingConfig config, Path folder) {
        this.config = config;
        this.folder = folder;
    }

    /** @param packages what the tests can import: the binding's own npm packages and those it stands on */
    static TestRuntime of(BindingConfig config, Path folder, List<NpmPackage> packages) throws IOException {
        Files.createDirectories(folder);
        return switch (config.runtime()) {
            case "workerd" -> new Workerd(config, folder);
            case "bun" -> new Bun(config, folder, packages);
            default -> throw new IllegalArgumentException("runtime in binding.toml is workerd, bun or none, not " + config.runtime());
        };
    }

    static String platform(String windows, String mac, String macArm, String linux, String linuxArm) {
        var os = System.getProperty("os.name").toLowerCase();
        var arm = System.getProperty("os.arch").equals("aarch64");
        return os.contains("win") ? windows : os.contains("mac") ? arm ? macArm : mac : arm ? linuxArm : linux;
    }

    static Path binary(String npm, String version, String name) throws IOException {
        var exe = Npm.get(npm, version, null).folder().resolve("bin").resolve(System.getProperty("os.name").toLowerCase().contains("win") ? name + ".exe" : name);
        exe.toFile().setExecutable(true);
        return exe;
    }

    static String resource(String name) throws IOException {
        try (var in = TestRuntime.class.getResourceAsStream("/teavmfans/ts2jso/" + name)) { return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n"); }
    }

    String harness(String name, String questions) throws IOException { return resource(name).replace("@conformance@", resource("conformance.js.txt").replace("@questions@", questions)); }

    abstract JsonNode run(String questions, boolean tests) throws IOException, InterruptedException;

    /** Starts a program and reads the one line of its output that holds the answer. */
    JsonNode answer(String name, List<String> command) throws IOException, InterruptedException {
        var log = run(name, folder, command);
        for (var line : Files.readAllLines(log)) if (line.contains("TS2JSO {")) return Json.tree(line.substring(line.indexOf("TS2JSO {") + 7));
        throw new IOException(name + " gave no answer:\n" + Files.readAllLines(log).stream().limit(30).collect(Collectors.joining("\n")));
    }

    static Path run(String name, Path folder, List<String> command) throws IOException, InterruptedException {
        var log = folder.resolve(name + ".log");
        var p = new ProcessBuilder(command).directory(folder.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        if (p.waitFor(3, TimeUnit.MINUTES)) return log;
        p.destroyForcibly();
        throw new IOException(name + " did not finish in 3 minutes, see " + log);
    }
}
