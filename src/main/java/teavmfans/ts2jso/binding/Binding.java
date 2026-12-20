package teavmfans.ts2jso.binding;

import module java.base;
import teavmfans.ts2jso.map.Generator;
import teavmfans.ts2jso.model.JDecl;
import teavmfans.ts2jso.print.JavaPrinter;

/** A binding project: the folder that holds what is specific to one library. */
public final class Binding {
    public static final String GENERATED = "target/generated-sources/ts2jso", VERSION = "0.1", RUNTIME = "0.2";
    final Path dir;
    final BindingConfig config;
    final Lock lock;
    List<Binding> directs;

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
        var all = new Libraries(this, withAbsent);
        var own = all.own();
        var rules = own.patcher().rules();
        all.others().forEach(o -> rules.include(o.patcher().rules()));
        var g = new Generator(all.libraries(), rules);
        var model = g.run();
        own.patcher().modelled(model);
        var stale = new ArrayList<>(rules.stale());
        own.unmatched().forEach(n -> stale.add("overrides.d.ts " + n));
        if (!stale.isEmpty()) throw new StalePatch(stale.stream().map(own.patcher().ids()::shownIn).toList());
        var dependencies = new ArrayList<Dependency>();
        for (var o : all.others()) {
            var made = new ArrayList<>(o.libraries().stream().flatMap(l -> g.decls(l).stream()).toList());
            o.patcher().modelled(made);
            dependencies.add(new Dependency(o.binding(), printed(made)));
        }
        directs = own.direct().stream().sorted(Comparator.comparing(b -> b.config().artifact())).toList();
        return new Generation(printed(model), model, g.report(), Generator.api(model), rules, own.integrity(), dependencies, own.patcher().ids(), config.atRuntime());
    }

    static SortedMap<String, String> printed(List<JDecl> model) {
        var java = new TreeMap<String, String>();
        model.forEach(d -> java.put(d.fullName().replace('.', '/') + ".java", JavaPrinter.print(d)));
        return java;
    }

    /** npm's hash of a package as the lock has it; null when the lock is about another version. */
    String knownIntegrity(NpmPackage p) {
        if (!p.npm().equals(config.npm())) return lock.together().get(p.npm() + " " + p.version());
        return p.npm().equals(lock.npm()) && p.version().equals(lock.version()) ? lock.integrity() : null;
    }

    /** The bindings this one's declarations import from, as the lock names them or the last generation found them. */
    List<Binding> directs() throws IOException {
        if (directs != null) return directs;
        directs = new ArrayList<>();
        if (!lock.dependencies().isEmpty()) try (var s = Files.list(dir.getParent())) {
            for (var d : s.filter(d -> Files.exists(d.resolve("binding.toml"))).sorted().toList()) {
                var b = new Binding(d);
                if (lock.dependencies().containsKey(b.config().artifact())) directs.add(b);
            }
        }
        return directs;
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
        for (var e : Notices.of(config).entrySet()) put(dir.resolve(Notices.FOLDER).resolve(e.getKey()), e.getValue());
        put(dir.resolve("report.jsonl"), g.report().jsonl());
        put(dir.resolve("api.txt"), g.api());
        lock.npm(config.npm()).version(config.version()).integrity(g.integrity().get(config.npm())).generator(VERSION).patch(Digest.sha256(Digest.read(dir, "patch", "src/main/java"))).output(outputDigest(g.java()))
                .files(g.java().size());
        lock.together().clear();
        Stream.concat(config.together().stream(), config.inlined().stream()).forEach(p -> lock.together().put(p.npm() + " " + p.version(), g.integrity().get(p.npm())));
        lock.dependencies().clear();
        for (var b : directs()) lock.dependencies().put(b.config().artifact(), b.version());
        save();
    }

    public void save() throws IOException {
        put(lockFile(), Json.pretty(lock));
        put(dir.resolve("pom.xml"), Pom.text(this));
        put(dir.resolve(DocPage.FILE), DocPage.text(this));
    }

    /** Takes a score as the one to keep to. */
    public void keep(Score score) throws IOException {
        lock.score(score).checked(lock.output());
        save();
    }

    /** What would be published: the Java, and which bindings it stands on. */
    public String outputDigest(SortedMap<String, String> java) throws IOException {
        var all = Digest.read(dir, "src/main/java", "src/main/resources");
        Notices.of(config).forEach((name, text) -> all.put("notice/" + name, text));
        for (var b : directs()) all.put("dependency/" + b.config().artifact(), b.next().version());
        java.forEach((name, text) -> all.put("generated/" + name, text));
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
        try {
            for (var b : directs()) if (!b.isReleased()) out.add("it depends on " + b.config().artifact() + " " + b.version() + ", which is not released");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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
