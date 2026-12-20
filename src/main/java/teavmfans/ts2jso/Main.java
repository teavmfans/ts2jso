package teavmfans.ts2jso;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import teavmfans.ts2jso.self.*;

@Command(name = "ts2jso", mixinStandardHelpOptions = true, version = "ts2jso 0.1.0",
        description = "Generates TeaVM JSO Java bindings from TypeScript declaration files.",
        subcommands = {InitCommand.class, ParseCommand.class, GenerateCommand.class, CheckCommand.class, LearnCommand.class, CurateCommand.class, VersionCommand.class,
                InstallCommand.class, UpdateCommand.class, UninstallCommand.class})
public final class Main {
    public static void main(String[] args) {
        var line = new CommandLine(new Main()).setExecutionExceptionHandler((e, _, _) -> {
            if (System.getenv("TS2JSO_TRACE") != null) e.printStackTrace();
            System.err.println("ts2jso: " + (e.getMessage() == null ? e : e.getMessage()));
            return 2;
        });
        System.exit(line.execute(args));
    }
}
