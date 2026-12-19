package teavmfans.ts2jso;

import module java.base;
import picocli.CommandLine.*;
import teavmfans.ts2jso.curate.Curation;

@Command(name = "curate", description = {"The AI step: write a prompt file for a coding agent from what the generator could not settle.",
        "Skipped when nothing is open, unless --force. The result is judged by 'curate --verify', never by the agent."})
final class CurateCommand implements Callable<Integer> {
    enum Runner { file, proj, command }

    @Parameters(index = "0", defaultValue = ".", description = "The binding project (a folder with binding.toml)")
    Path dir;

    @Option(names = "--force", description = "Write a task also when nothing is open")
    boolean force;

    @Option(names = "--verify", description = "Judge the result of the newest task: exit 0 when it is accepted")
    boolean verify;

    @Option(names = "--runner", defaultValue = "file", description = "file: write the prompt and stop; proj: also make a PRP of it; command: start curationCommand of binding.toml and verify (default ${DEFAULT-VALUE})")
    Runner runner;

    @Option(names = "--rounds", defaultValue = "3", description = "With --runner command: how often to send it back (default ${DEFAULT-VALUE})")
    int rounds;

    @Override
    public Integer call() throws Exception {
        var c = new Curation(dir.toAbsolutePath().normalize());
        if (verify) return judge(c.verify());
        var prompt = c.write(force);
        if (prompt == null) { System.out.println("nothing is open: no AI step needed (--force to have one anyway)"); return 0; }
        System.out.println("prompt: " + prompt);
        return switch (runner) {
            case file -> 0;
            case proj -> new ProcessBuilder("proj", "prp", "new", "Curate " + dir.toAbsolutePath().normalize().getFileName() + ": " + prompt, "--dir", dir.toAbsolutePath().getParent().toString()).inheritIO().start().waitFor();
            case command -> run(c, prompt);
        };
    }

    int run(Curation c, Path prompt) throws Exception {
        for (var i = 1; i <= rounds; i++) {
            System.out.println("round " + i + " of " + rounds);
            c.start(prompt);
            if (judge(c.verify()) == 0) return 0;
        }
        return 1;
    }

    static int judge(List<String> missing) {
        missing.forEach(m -> System.out.println("missing: " + m));
        System.out.println(missing.isEmpty() ? "ACCEPTED" : "NOT ACCEPTED: " + missing.size() + " points, added to the prompt file");
        return missing.isEmpty() ? 0 : 1;
    }
}
