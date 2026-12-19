package teavmfans.ts2jso;

import module java.base;
import picocli.CommandLine.*;
import teavmfans.ts2jso.binding.Binding;
import teavmfans.ts2jso.check.Check;

@Command(name = "learn", description = "Ask the real runtime which declared names exist and write the others to patch/absent.txt.")
final class LearnCommand implements Callable<Integer> {
    @Parameters(index = "0", defaultValue = ".", description = "The binding project (a folder with binding.toml)")
    Path dir;

    @Override
    public Integer call() throws Exception {
        var b = new Binding(dir);
        System.out.println(new Check(b).learn().size() + " names are not there at run time, written to " + b.absentFile());
        return 0;
    }
}
