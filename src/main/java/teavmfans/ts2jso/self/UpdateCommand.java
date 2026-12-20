package teavmfans.ts2jso.self;

import module java.base;
import jarrunner.jr.apputils.*;
import picocli.CommandLine.*;

@Command(name = "update", description = "Move ts2jso to the newest release.", footer = {"", "--check only says whether there is a newer one: exit 0 current, 10 newer, 1 error."})
public final class UpdateCommand implements Callable<Integer> {
    @Option(names = "--check", description = "Only say whether there is a newer release")
    boolean check;

    @Override
    public Integer call() {
        var r = check ? Updater.check() : Updater.update();
        System.out.println(r.message());
        if (r.status() == UpdateResult.Status.NEWER) return check ? 10 : 1;
        return r.ok() ? 0 : 1;
    }
}
