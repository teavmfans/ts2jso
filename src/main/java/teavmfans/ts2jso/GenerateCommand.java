package teavmfans.ts2jso;

import module java.base;
import picocli.CommandLine.*;
import teavmfans.ts2jso.binding.Binding;

@Command(name = "generate", description = "Generate a binding project's Java, report.jsonl, api.txt, lock file and pom.xml.")
final class GenerateCommand implements Callable<Integer> {
    @Parameters(index = "0", defaultValue = ".", description = "The binding project (a folder with binding.toml)")
    Path dir;

    @Override
    public Integer call() throws IOException {
        var b = new Binding(dir);
        var g = b.generate();
        b.write(g);
        System.out.println(g.java().size() + " files; " + g.report().score());
        g.report().reasons().forEach((r, n) -> System.out.println("  " + n + " " + r));
        return 0;
    }
}
