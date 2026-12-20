package teavmfans.ts2jso.self;

import module java.base;
import jarrunner.jr.apputils.Install;
import picocli.CommandLine.Command;

@Command(name = "uninstall", description = "Remove what 'ts2jso install' put in place. Downloaded npm packages in ~/teavmfans/ts2jso stay.")
public final class UninstallCommand implements Callable<Integer> {
    @Override
    public Integer call() throws IOException {
        if (!Posix.isWindows()) return Posix.uninstall();
        var r = Install.uninstall("ts2jso", System.out::println);
        r.problems().forEach(p -> System.err.println("ts2jso: " + p));
        return r.problems().isEmpty() ? 0 : 1;
    }
}
