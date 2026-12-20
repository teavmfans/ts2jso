package teavmfans.ts2jso.check;

import module java.base;
import com.fasterxml.jackson.databind.JsonNode;
import teavmfans.ts2jso.binding.*;
import teavmfans.ts2jso.report.ReportLine;

/** Says with one line per step and one exit code whether a binding is good. */
public final class Check {
    final Binding b;
    final Path work, classes;
    final String classpath = System.getProperty("java.class.path");
    final List<String> failures = new ArrayList<>();
    long since = System.nanoTime();
    Generation g;
    /** The compiled bindings of other packages. */
    final List<Path> others = new ArrayList<>();
    Score score;
    boolean quick, accept;

    public Check(Binding b) {
        this.b = b;
        this.work = b.dir().resolve("target/check");
        this.classes = work.resolve("classes");
    }

    /** Without the second generation and without TeaVM's look at every method; the score is not kept. */
    public Check quick(boolean quick) { this.quick = quick; return this; }

    /** Takes the score as it is, also when it is worse than the last one. */
    public Check accept(boolean accept) { this.accept = accept; return this; }

    public List<String> run() throws Exception {
        clean(work);
        g = b.generate();
        step("generation", g.java().size() + " files, " + g.score().text() + ", patch lines " + g.rules().size(), List.of());
        score = g.score();
        if (!quick) step("second run", "byte-identical", b.generate().java().equals(g.java()) ? List.of() : List.of("the second generation differs from the first"));
        b.write(g);
        if (!dependencies() || !javac()) return failures;
        if (!quick) probe();
        runtime();
        judge();
        if (failures.isEmpty() && !quick) b.keep(score);
        return failures;
    }

    void step(String name, String detail, List<String> errors) {
        var now = System.nanoTime();
        System.out.println((errors.isEmpty() ? "ok    " : "FAIL  ") + name + ": " + (errors.isEmpty() ? detail : errors.size() + " problems") + " (" + (now - since) / 100_000_000 / 10.0 + " s)");
        since = now;
        errors.stream().limit(80).forEach(e -> System.out.println("        " + e.replace("\n", "\n        ")));
        errors.forEach(e -> failures.add(name + ": " + e));
    }

    /** The bindings this one stands on, compiled from what this run made of them. That has to be what their own runs make. */
    boolean dependencies() throws IOException {
        if (g.dependencies().isEmpty()) return true;
        var errors = new ArrayList<String>();
        var sources = new ArrayList<Path>();
        for (var d : g.dependencies()) {
            var c = d.binding().config();
            if (!d.binding().outputDigest(d.java()).equals(quick ? d.binding().lock().output() : d.binding().lock().checked())) errors.add(c.artifact() + " is not what its own last check passed: run ts2jso check on " + d.binding().dir().getFileName() + " first");
            for (var e : d.java().entrySet()) write(work.resolve("others/java").resolve(e.getKey()), e.getValue());
            sources.addAll(JavaBuild.sources(d.binding().dir().resolve("src/main/java")));
        }
        sources.addAll(JavaBuild.sources(work.resolve("others/java")));
        others.add(work.resolve("others/classes"));
        if (errors.isEmpty()) errors.addAll(JavaBuild.compile(sources, others.getFirst(), classpath, 21, null));
        step("dependencies", g.dependencies().stream().map(d -> d.binding().config().artifact() + " " + d.binding().version()).collect(Collectors.joining(", ")), errors);
        return errors.isEmpty();
    }

    /** What is compiled against: this binding when it is compiled already, the bindings it stands on, and the tool's own libraries. */
    String path(Path... own) { return Stream.concat(Stream.concat(Arrays.stream(own), others.stream()).map(Path::toString), Stream.of(classpath)).collect(Collectors.joining(File.pathSeparator)); }

    List<Path> classes(Path... own) { return Stream.concat(Arrays.stream(own), others.stream()).toList(); }

    boolean javac() throws IOException {
        var sources = new ArrayList<>(JavaBuild.sources(b.dir().resolve(Binding.GENERATED)));
        sources.addAll(JavaBuild.sources(b.dir().resolve("src/main/java")));
        var errors = JavaBuild.compile(sources, classes, path(), 21, null);
        step("javac", sources.size() + " files at release 21", errors);
        return errors.isEmpty();
    }

    void probe() throws Exception {
        var probe = new Probe();
        var folder = work.resolve("probe");
        for (var e : probe.sources(g.decls()).entrySet()) write(folder.resolve("java").resolve(e.getKey()), e.getValue());
        var errors = JavaBuild.compile(JavaBuild.sources(folder.resolve("java")), folder.resolve("classes"), path(classes), 21, null);
        if (errors.isEmpty()) errors = TeaVmBuild.compile(Probe.MAIN, classes(folder.resolve("classes"), classes), folder, "probe.js");
        step("TeaVM", probe.calls + " methods accepted", errors);
        if (b.config().webassembly() && errors.isEmpty()) step("TeaVM, WebAssembly", probe.calls + " methods accepted", TeaVmBuild.compile(Probe.MAIN, classes(folder.resolve("classes"), classes), folder, "probe.wasm"));
    }

    void runtime() throws Exception {
        if (b.config().runtime().equals("none")) return;
        var folder = work.resolve("run");
        Files.createDirectories(folder);
        var tests = tests(folder, "tests.js");
        if (tests < 0) return;
        var answer = TestRuntime.of(b.config(), folder, packages(g)).run(Conformance.questions(g), tests > 0);
        var missing = new ArrayList<String>();
        missing(answer).forEach(m -> missing.add(m + " does not exist at run time"));
        var asked = answer.path("asked").asInt();
        step("conformance", asked + "/" + asked + " names exist in " + b.config().runtime(), missing);
        score.conformance(asked - missing.size());
        score.tests(tests == 0 ? 0 : passed("tests", tests, answer));
        if (tests > 0 && b.config().webassembly()) webAssembly();
    }

    /** The same tests with TeaVM's WebAssembly backend. */
    void webAssembly() throws Exception {
        if (!b.config().runtime().equals("bun")) throw new IllegalArgumentException("webassembly in binding.toml needs runtime = \"bun\"");
        var folder = work.resolve("run-wasm");
        Files.createDirectories(folder);
        var tests = tests(folder, "tests.wasm");
        if (tests < 0) return;
        TeaVmBuild.loader(folder.resolve("runtime.js"));
        write(folder.resolve("tests.js"), TestRuntime.resource("tests-wasm.js.txt"));
        passed("tests, WebAssembly", tests, TestRuntime.of(b.config(), folder, packages(g)).run("[]", true));
    }

    int passed(String name, int tests, JsonNode answer) {
        var lines = answer.path("tests").asText().lines().toList();
        step(name, lines.size() + "/" + tests, Stream.concat(lines.stream().filter(l -> !l.startsWith("ok")), lines.size() == tests ? Stream.empty() : Stream.of("only " + lines.size() + " of " + tests + " tests ran")).toList());
        return (int) lines.stream().filter(l -> l.startsWith("ok")).count();
    }

    static List<NpmPackage> packages(Generation g) { return Stream.concat(g.packages().stream(), g.dependencies().stream().flatMap(d -> d.binding().config().atRuntime().stream())).toList(); }

    List<String> missing(JsonNode answer) {
        var out = new ArrayList<String>();
        answer.path("missing").forEach(m -> { if (!b.config().notInTestRuntime().contains(m.asText())) out.add(m.asText()); });
        return out;
    }

    /** Asks the real runtime for every name and writes those it does not have to patch/absent.txt. */
    public List<String> learn() throws Exception {
        var made = b.generate(false);
        var absent = missing(TestRuntime.of(b.config(), work.resolve("learn"), packages(made)).run(Conformance.questions(made), false));
        write(b.absentFile(), "# Written by ts2jso learn: declared in TypeScript, but not there in " + b.config().runtime() + " " + b.config().runtimeVersion()
                + (b.config().compatibilityDate() == null ? "" : ", compatibility date " + b.config().compatibilityDate()) + ".\n# A class listed here gets no constructor and no instanceof; a method or function is left out.\n" + String.join("\n", absent) + "\n");
        return absent;
    }

    /** Compiles src/test/java to one file; the number of tests, or -1 when that failed. */
    int tests(Path folder, String file) throws Exception {
        var sources = JavaBuild.sources(b.dir().resolve("src/test/java"));
        if (sources.isEmpty()) return 0;
        var out = folder.resolve("classes");
        var path = path(classes);
        var errors = JavaBuild.compile(sources, out, path, 25, null);
        if (errors.isEmpty()) {
            var found = TestMain.find(out, path);
            write(folder.resolve("java/TestMain.java"), TestMain.source(found));
            errors = JavaBuild.compile(List.of(folder.resolve("java/TestMain.java")), out, out + File.pathSeparator + path, 25, null);
            if (errors.isEmpty()) errors = TeaVmBuild.compile(TestMain.MAIN, classes(out, classes), folder, file);
            if (errors.isEmpty()) return found.size();
        }
        step(file, "", errors);
        return -1;
    }

    void judge() {
        step("score", score.text() + "; open items: " + open().size(), accept ? List.of() : score.worseThan(b.lock().score()));
    }

    /** Declarations with a remark that nobody has settled yet: neither the general rules, nor binding.toml, nor a patch line. */
    public List<ReportLine> open() {
        return g.report().lines().stream().filter(r -> r.accepted() == null && r.reasons().stream().anyMatch(x -> !b.config().allows(x))).toList();
    }

    public Map<String, Long> openReasons() {
        var out = new TreeMap<String, Long>();
        open().forEach(r -> r.reasons().stream().filter(x -> !b.config().allows(x)).forEach(x -> out.merge(x, 1L, Long::sum)));
        return out;
    }

    public Score score() { return score; }

    public Generation generation() { return g; }

    static void write(Path f, String text) throws IOException {
        Files.createDirectories(f.getParent());
        Files.writeString(f, text);
    }

    static void clean(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) return;
        try (var s = Files.walk(folder)) { for (var p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
    }
}
