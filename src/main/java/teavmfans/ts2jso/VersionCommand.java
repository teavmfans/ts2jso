package teavmfans.ts2jso;

import module java.base;
import picocli.CommandLine.*;
import teavmfans.ts2jso.binding.Binding;

@Command(name = "version", description = {"The Maven version of a binding: <npm version>-<revision>.",
        "The revision goes up by itself when what would be published changes, so a published version is never overwritten."})
final class VersionCommand implements Callable<Integer> {
    @Parameters(index = "0", defaultValue = ".", description = "The binding project (a folder with binding.toml)")
    Path dir;

    @Option(names = "--release", description = "Fix the next revision: the pom gets its final version, ready for mvn deploy. Nothing is published by this.")
    boolean release;

    @Option(names = "--npm", paramLabel = "VERSION", description = "Move to another version of the npm package (then run learn and check)")
    String npm;

    @Override
    public Integer call() throws IOException {
        if (npm != null) {
            Binding.moveTo(dir, npm);
            System.out.println("binding.toml says " + npm + " now. Next: ts2jso learn, then ts2jso check.");
            return 0;
        }
        var b = new Binding(dir);
        b.lock().releases().forEach(r -> System.out.println("released: " + r.version() + "  " + r.output().substring(0, 12)));
        var obstacles = b.obstacles();
        if (release && !b.isReleased() && !obstacles.isEmpty()) {
            obstacles.forEach(o -> System.out.println("cannot release: " + o));
            return 1;
        }
        if (release) b.release(); else b.save();
        System.out.println("version now: " + b.version() + (b.isReleased() ? " (this content is released, nothing new to publish)" : ""));
        if (!release && !b.isReleased()) obstacles.forEach(o -> System.out.println("before a release: " + o));
        return 0;
    }
}
