package teavmfans.ts2jso.self;

import module java.base;

/** On macOS and Linux a command is one file in ~/.local/bin. */
final class Posix {
    static final Path COMMAND = Path.of(System.getProperty("user.home"), ".local", "bin", "ts2jso");

    private Posix() {}

    static boolean isWindows() { return System.getProperty("os.name").toLowerCase().contains("win"); }

    static int install(Path exe) throws IOException {
        Files.createDirectories(COMMAND.getParent());
        if (!Files.exists(COMMAND) || !Files.isSameFile(exe, COMMAND)) Files.copy(exe, COMMAND, StandardCopyOption.REPLACE_EXISTING);
        Files.setPosixFilePermissions(COMMAND, PosixFilePermissions.fromString("rwxr-xr-x"));
        System.out.println("ts2jso is installed as " + COMMAND + ". " + COMMAND.getParent() + " has to be on your PATH.");
        return 0;
    }

    static int uninstall() throws IOException {
        System.out.println(Files.deleteIfExists(COMMAND) ? "removed " + COMMAND : "nothing to remove at " + COMMAND);
        return 0;
    }
}
