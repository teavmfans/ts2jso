package teavmfans.ts2jso;

import module java.base;
import picocli.CommandLine.*;
import teavmfans.ts2jso.parse.*;

@Command(name = "parse", description = "Parse .d.ts files (or folders of them) and report what was read and what failed.")
final class ParseCommand implements Callable<Integer> {
    @Parameters(arity = "1..*", description = "Files or folders")
    List<Path> paths;

    @Option(names = "--errors", description = "Most diagnostics to print per file (default ${DEFAULT-VALUE})")
    int maxErrors = 5;

    @Option(names = "--quiet", description = "Print only files with errors and the totals")
    boolean quiet;

    @Option(names = "--roundtrip", description = "Print every type, parse it again and check the second print matches the first")
    boolean roundtrip;

    @Override
    public Integer call() throws IOException {
        var stats = new Stats();
        var rt = new RoundTrip();
        var started = System.nanoTime();
        var failedFiles = 0;
        for (var file : files()) {
            var text = Files.readString(file);
            var result = DtsParser.parse(file.toString(), text);
            stats.add(result.decls());
            if (roundtrip) rt.decls(result.decls());
            stats.lines += text.lines().count();
            stats.files++;
            var diags = result.diagnostics();
            if (!diags.isEmpty()) failedFiles++;
            if (diags.isEmpty() && quiet) continue;
            System.out.println(file + ": " + result.decls().size() + " top-level, " + diags.size() + " errors");
            diags.stream().limit(maxErrors).forEach(d -> System.out.println("  line " + d.getLine() + ": " + d.getMessage()));
            stats.errors += diags.size();
        }
        var ms = (System.nanoTime() - started) / 1_000_000;
        System.out.println(stats.summary() + "; files with errors " + failedFiles + "; " + ms + " ms");
        if (roundtrip) {
            System.out.println("round trip: " + rt.checked + " types checked, " + rt.failed + " mismatches (first 50 shown)");
            rt.mismatches.forEach(m -> System.out.println("  " + m));
        }
        return failedFiles == 0 ? 0 : 1;
    }

    List<Path> files() throws IOException {
        var out = new ArrayList<Path>();
        for (var p : paths) {
            if (!Files.isDirectory(p)) out.add(p);
            else try (var s = Files.find(p, 64, (f, a) -> a.isRegularFile() && f.getFileName().toString().endsWith(".d.ts"))) {
                s.sorted().forEach(out::add);
            }
        }
        return out;
    }
}
