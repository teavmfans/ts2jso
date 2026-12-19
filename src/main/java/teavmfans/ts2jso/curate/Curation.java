package teavmfans.ts2jso.curate;

import module java.base;
import teavmfans.ts2jso.binding.*;
import teavmfans.ts2jso.check.Check;

/** The AI step: writes the task, hands it to a runner, and judges the result by running the check itself. */
public final class Curation {
    final Path dir;

    public Curation(Path dir) { this.dir = dir; }

    Path folder() { return dir.resolve("curation"); }

    /** The newest task, or null. */
    Path latest() throws IOException {
        if (!Files.isDirectory(folder())) return null;
        try (var s = Files.list(folder())) { return s.filter(f -> f.toString().endsWith("-task.json")).max(Comparator.naturalOrder()).orElse(null); }
    }

    static Path prompt(Path task) { return task.resolveSibling(task.getFileName().toString().replace(".json", ".md")); }

    /** Returns the prompt file, or null when nothing is open and nobody insists. */
    public Path write(boolean force) throws Exception {
        var b = new Binding(dir);
        if (b.config().curation().equals("never")) throw new IllegalStateException("curation = \"never\" in binding.toml");
        var check = new Check(b).quick(true);
        var failures = check.run();
        if (check.generation() == null) throw new IllegalStateException("nothing to curate yet, the check fails: " + failures.getFirst());
        var open = check.open();
        if (open.isEmpty() && !force) return null;
        var tests = Objects.requireNonNullElse(check.score().tests(), 0);
        var reasons = List.copyOf(check.openReasons().keySet());
        var task = new Task().started(LocalDate.now().toString()).items(open.stream().map(r -> r.id()).toList()).reasons(reasons).testsBefore(tests).testsWanted(tests + reasons.size());
        Files.createDirectories(folder());
        var file = folder().resolve(LocalDate.now() + "-task.json");
        for (var i = 2; Files.exists(file); i++) file = folder().resolve(LocalDate.now() + "-" + i + "-task.json");
        Files.writeString(file, Json.pretty(task));
        Files.writeString(prompt(file), Prompt.text(b, task, open, check.score()));
        return prompt(file);
    }

    /** Runs the whole check again and compares with the task. What is still missing, empty when it is accepted. */
    public List<String> verify() throws Exception {
        var file = latest();
        if (file == null) throw new IllegalStateException("no task in " + folder());
        var task = Json.read(file, Task.class);
        var check = new Check(new Binding(dir));
        var missing = new ArrayList<>(check.run());
        if (check.generation() == null) return missing;
        missing.addAll(missing(task, check.open().stream().map(r -> r.id()).collect(Collectors.toSet()), Objects.requireNonNullElse(check.score().tests(), 0)));
        if (!missing.isEmpty()) sendBack(file, task, missing);
        return missing;
    }

    /** What the task asked for and is not there, given the declarations open now and the number of passing tests. */
    static List<String> missing(Task task, Set<String> open, int tests) {
        var out = new ArrayList<String>();
        task.items().stream().filter(open::contains).forEach(id -> out.add("still open: " + id));
        open.stream().filter(id -> !task.items().contains(id)).sorted().forEach(id -> out.add("new open item: " + id));
        if (tests < task.testsWanted()) out.add("passing tests: " + tests + ", wanted " + task.testsWanted() + " (one new test for each kind of item)");
        return out;
    }

    static void sendBack(Path file, Task task, List<String> missing) throws IOException {
        Files.writeString(prompt(file), "\n## Round " + (task.round() + 1) + ": not accepted yet\n\nThe check was run independently. Still missing:\n\n"
                + missing.stream().limit(60).map(m -> "- " + m.replace("\n", " ")).collect(Collectors.joining("\n")) + "\n", StandardOpenOption.APPEND);
        Files.writeString(file, Json.pretty(task.round(task.round() + 1)));
    }

    /** Starts the configured program with the prompt and waits for it. */
    public int start(Path prompt) throws IOException, InterruptedException {
        var command = new Binding(dir).config().curationCommand();
        if (command.isEmpty()) throw new IllegalStateException("no curationCommand in binding.toml, for example [\"claude\", \"-p\", \"Read {prompt} and do what it says.\"]");
        return new ProcessBuilder(command.stream().map(a -> a.replace("{prompt}", prompt.toString())).toList()).directory(dir.toFile()).inheritIO().start().waitFor();
    }
}
