package teavmfans.ts2jso;

import module java.base;
import picocli.CommandLine.*;
import teavmfans.ts2jso.binding.Binding;
import teavmfans.ts2jso.check.Check;

@Command(name = "check", description = "Generate a binding, compile it with javac and TeaVM, and run it against the real library. Exit 0 only when all of it is good.")
final class CheckCommand implements Callable<Integer> {
    @Parameters(index = "0", defaultValue = ".", description = "The binding project (a folder with binding.toml)")
    Path dir;

    @Option(names = "--quick", description = "Leave out the second generation and TeaVM's look at every method")
    boolean quick;

    @Option(names = "--accept-score", description = "Take the score as the new one to keep to, even when it is worse")
    boolean accept;

    @Override
    public Integer call() throws Exception {
        var check = new Check(new Binding(dir)).quick(quick).accept(accept);
        var failures = check.run();
        check.openReasons().forEach((reason, n) -> System.out.println("  open: " + n + " " + reason + " (see ts2jso curate)"));
        System.out.println(failures.isEmpty() ? "GOOD" : "NOT GOOD: " + failures.size() + " problems");
        return failures.isEmpty() ? 0 : 1;
    }
}
