package teavmfans.ts2jso.binding;

import module java.base;
import teavmfans.ts2jso.ast.TsDecl;
import teavmfans.ts2jso.map.Generator;
import teavmfans.ts2jso.parse.DtsParser;
import teavmfans.ts2jso.patch.*;
import teavmfans.ts2jso.print.JavaPrinter;

/** A binding project: the folder that holds what is specific to one library. */
public final class Binding {
    public static final String GENERATED = "target/generated-sources/ts2jso", VERSION = "0.1", RUNTIME = "0.1-SNAPSHOT";
    final Path dir;
    final BindingConfig config;
    final Lock lock;

    public Binding(Path dir) throws IOException {
        this.dir = dir.toAbsolutePath().normalize();
        if (!Files.exists(this.dir.resolve("binding.toml"))) throw new IllegalArgumentException("no binding.toml in " + this.dir);
        this.config = Json.read(this.dir.resolve("binding.toml"), BindingConfig.class);
        this.lock = Files.exists(lockFile()) ? Json.read(lockFile(), Lock.class) : new Lock();
    }

    public Path dir() { return dir; }
    public BindingConfig config() { return config; }
    public Lock lock() { return lock; }
    public Path absentFile() { return dir.resolve("patch/absent.txt"); }
    Path lockFile() { return dir.resolve("binding.lock.json"); }

    public Generation generate() throws IOException { return generate(true); }

    /** @param withAbsent false to ignore patch/absent.txt, when it is about to be written anew */
    public Generation generate(boolean withAbsent) throws IOException {
        var sameVersion = config.npm().equals(lock.npm()) && config.version().equals(lock.version());
        var pack = Npm.get(config.npm(), config.version(), sameVersion ? lock.integrity() : null);
        var parsed = DtsParser.parse(pack.folder().resolve(config.types()));
        if (!parsed.diagnostics().isEmpty()) throw new IllegalArgumentException(config.types() + " does not parse: line " + parsed.diagnostics().getFirst().line() + ": " + parsed.diagnostics().getFirst().message());
        var patcher = PatchLoader.load(dir.resolve("patch"), dir.resolve("target/patch-classes"));
        if (withAbsent && Files.exists(absentFile())) patcher.rules().absent(Files.readAllLines(absentFile()).stream().filter(l -> !l.isBlank() && !l.startsWith("#")).toList());
        var missing = new ArrayList<String>();
        var decls = patcher.parsed(overridden(parsed.decls(), missing));
        var g = new Generator(config.pkg(), decls, patcher.rules());
        var model = g.run();
        patcher.modelled(model);
        var java = new TreeMap<String, String>();
        model.forEach(d -> java.put(d.fullName().replace('.', '/') + ".java", JavaPrinter.print(d)));
        var stale = new ArrayList<>(patcher.rules().stale());
        missing.forEach(n -> stale.add("overrides.d.ts " + n));
        if (!stale.isEmpty()) throw new StalePatch(stale);
        return new Generation(java, model, g.report(), Generator.api(model), patcher.rules(), pack.integrity());
    }

    List<TsDecl> overridden(List<TsDecl> own, List<String> missing) throws IOException {
        var file = dir.resolve("patch/overrides.d.ts");
        if (!Files.exists(file)) return own;
        var parsed = DtsParser.parse(file);
        if (!parsed.diagnostics().isEmpty()) throw new IllegalArgumentException("patch/overrides.d.ts does not parse: line " + parsed.diagnostics().getFirst().line() + ": " + parsed.diagnostics().getFirst().message());
        return Overrides.apply(own, parsed.decls(), missing);
    }

    /** Writes the Java, the report, the signatures, the pom and the lock; leaves a file alone when its text is the same. */
    public void write(Generation g) throws IOException {
        var out = dir.resolve(GENERATED);
        var keep = new HashSet<Path>();
        for (var e : g.java().entrySet()) {
            var f = out.resolve(e.getKey());
            keep.add(f);
            put(f, e.getValue());
        }
        try (var old = Files.walk(out)) { for (var f : old.filter(p -> Files.isRegularFile(p) && !keep.contains(p)).toList()) Files.delete(f); }
        put(dir.resolve("report.jsonl"), g.report().jsonl());
        put(dir.resolve("api.txt"), g.api());
        lock.npm(config.npm()).version(config.version()).integrity(g.integrity()).generator(VERSION).patch(Digest.sha256(Digest.read(dir, "patch", "src/main/java"))).output(outputDigest(g))
                .files(g.java().size());
        save();
    }

    public void save() throws IOException {
        put(lockFile(), Json.pretty(lock));
        put(dir.resolve("pom.xml"), Pom.text(this));
    }

    /** Takes a score as the one to keep to. */
    public void keep(Score score) throws IOException {
        lock.score(score).checked(lock.output());
        save();
    }

    String outputDigest(Generation g) throws IOException {
        var all = Digest.read(dir, "src/main/java");
        g.java().forEach((name, text) -> all.put("generated/" + name, text));
        return Digest.sha256(all);
    }

    static void put(Path f, String text) throws IOException {
        if (Files.exists(f) && Files.readString(f).equals(text)) return;
        Files.createDirectories(f.getParent());
        Files.writeString(f, text);
    }

    /** {@code <npm version>-<revision>}; the revision goes up only when what is published would change. */
    public Release next() {
        var last = lock.releases().stream().filter(r -> r.npmVersion().equals(config.version())).reduce((_, b) -> b).orElse(null);
        if (last != null && last.output().equals(lock.output())) return last;
        return new Release().npmVersion(config.version()).revision(last == null ? 1 : last.revision() + 1).output(lock.output());
    }

    public boolean isReleased() { return lock.releases().contains(next()); }

    /** The version the pom carries now. */
    public String version() { return next().version() + (isReleased() ? "" : "-SNAPSHOT"); }

    /** Why this binding cannot be released now; empty when it can. */
    public List<String> obstacles() {
        var out = new ArrayList<String>();
        if (lock.output() == null) out.add("nothing has been generated yet: ts2jso check");
        else if (!lock.output().equals(lock.checked())) out.add("what is there now has not passed the whole check: ts2jso check");
        if (RUNTIME.endsWith("-SNAPSHOT")) out.add("it depends on teavmfans-ts2jso-runtime " + RUNTIME + ", and Maven Central takes no snapshot dependency");
        return out;
    }

    /** Fixes the next revision for good: from now on this content has this version, and other content gets another. */
    public Release release() throws IOException {
        var next = next();
        if (!isReleased()) lock.releases().add(next);
        save();
        return next;
    }

    /** Moves the binding to another version of the npm package; everything else is found out by the next check. */
    public static void moveTo(Path dir, String npmVersion) throws IOException {
        var file = dir.resolve("binding.toml");
        var text = Files.readString(file);
        var line = Pattern.compile("(?m)^version\\s*=.*$").matcher(text);
        if (!line.find()) throw new IllegalArgumentException("no version line in " + file);
        Files.writeString(file, line.replaceFirst(Matcher.quoteReplacement("version = \"" + npmVersion + "\"")));
    }
}
