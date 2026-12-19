package teavmfans.ts2jso.patch;

import module java.base;
import teavmfans.ts2jso.check.JavaBuild;
import teavmfans.ts2jso.scope.Ids;

/** Compiles the Java files of a patch folder and runs the one that is a {@link LibraryPatch}. */
public final class PatchLoader {
    private PatchLoader() {}

    public static Patcher load(Path folder, Path classes, Ids ids) throws IOException {
        var patcher = new Patcher(ids);
        if (!Files.isDirectory(folder)) return patcher;
        var sources = JavaBuild.sources(folder);
        if (sources.isEmpty()) return patcher;
        var errors = JavaBuild.compile(sources, classes, System.getProperty("java.class.path"), 25, null);
        if (!errors.isEmpty()) throw new IllegalArgumentException("patch does not compile:\n" + String.join("\n", errors));
        try (var loader = new URLClassLoader(new URL[] {classes.toUri().toURL()}, PatchLoader.class.getClassLoader()); var found = Files.walk(classes)) {
            for (var f : found.filter(p -> p.toString().endsWith(".class")).sorted().toList()) {
                var c = loader.loadClass(classes.relativize(f).toString().replace(".class", "").replace(File.separatorChar, '.'));
                if (LibraryPatch.class.isAssignableFrom(c) && !c.isInterface()) ((LibraryPatch) c.getDeclaredConstructor().newInstance()).apply(patcher);
            }
            return patcher;
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("patch cannot be run: " + e, e);
        }
    }
}
