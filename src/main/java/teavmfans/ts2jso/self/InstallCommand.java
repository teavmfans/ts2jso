package teavmfans.ts2jso.self;

import module java.base;
import jarrunner.jr.apputils.*;
import picocli.CommandLine.*;

@Command(name = "install", description = "Install this ts2jso for this user, without administrator rights. Run it from the downloaded executable.",
        footer = {"", "Windows: curl.exe -fLo ts2jso.exe https://github.com/teavmfans/ts2jso/releases/latest/download/ts2jso.exe", "         .\\ts2jso.exe install", "Later: ts2jso update"})
public final class InstallCommand implements Callable<Integer> {
    @Option(names = "--no-path", description = "Windows: leave the user PATH as it is")
    boolean noPath;

    @Option(names = "--dir", paramLabel = "FOLDER", description = "Windows: install into this folder instead of the standard one")
    Path dir;

    @Override
    public Integer call() throws IOException {
        var exe = JrApp.exe().orElse(null);
        if (exe == null) throw new IOException("install runs from the ts2jso executable, not from a jar: https://github.com/teavmfans/ts2jso/releases/latest");
        if (!Posix.isWindows()) return Posix.install(exe);
        var install = Install.app("ts2jso").displayName("ts2jso").description("TeaVM bindings from TypeScript declarations").menuShortcut(false).onPath(!noPath);
        var r = (dir == null ? install : install.installDir(dir.toAbsolutePath())).run();
        r.problems().forEach(p -> System.err.println("ts2jso: " + p));
        if (!r.ok() || r.command() == null) return 1;
        System.out.println("ts2jso is installed in " + r.command().getParent() + (noPath ? "" : ". Open a new terminal to use it."));
        return 0;
    }
}
