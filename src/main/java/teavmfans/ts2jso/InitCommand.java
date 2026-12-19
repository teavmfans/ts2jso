package teavmfans.ts2jso;

import module java.base;
import picocli.CommandLine.*;
import teavmfans.ts2jso.binding.*;

@Command(name = "init", description = {"Start a binding project for an npm package: a folder with binding.toml.",
        "Says which packages its declarations import and whether they have a binding beside the new one."})
final class InitCommand implements Callable<Integer> {
    @Parameters(index = "0", paramLabel = "PACKAGE", description = "The npm package, with a version if not the latest: prosemirror-model or prosemirror-model@1.25.13")
    String npm;

    @Option(names = "--in", defaultValue = ".", paramLabel = "FOLDER", description = "The folder that holds the bindings")
    Path bindings;

    @Option(names = "--together", split = ",", paramLabel = "PACKAGE", description = "Packages that import this one back; they go into the same artifact")
    List<String> together = List.of();

    @Override
    public Integer call() throws IOException {
        var first = Npm.describe(npm);
        var others = new ArrayList<NpmPackage>();
        for (var t : together) others.add(Npm.describe(t));
        var dir = bindings.resolve(Npm.part(first.npm()).replace('_', '-')).toAbsolutePath().normalize();
        if (Files.exists(dir.resolve("binding.toml"))) throw new IllegalArgumentException("there is a binding already: " + dir);
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("binding.toml"), NewBinding.toml(first, others, Map.of()));
        var made = new NewBinding(dir);
        var needs = made.withoutBinding();
        if (!needs.isEmpty()) Files.writeString(dir.resolve("binding.toml"), NewBinding.toml(first, others, needs));
        System.out.println("written: " + dir.resolve("binding.toml"));
        needs.forEach((name, version) -> System.out.println("  needs " + name + " " + version + " when it runs"));
        made.imports().forEach((module, where) -> System.out.println("  imports " + module + ": " + where));
        System.out.println("Next: ts2jso learn " + dir + ", then ts2jso check " + dir);
        return 0;
    }
}
