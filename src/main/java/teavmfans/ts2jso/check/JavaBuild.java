package teavmfans.ts2jso.check;

import module java.base;
import module java.compiler;
import javax.tools.ToolProvider;

/** The JDK's own compiler, in process. */
public final class JavaBuild {
    private JavaBuild() {}

    public static List<Path> sources(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) return List.of();
        try (var s = Files.walk(folder)) { return s.filter(p -> p.toString().endsWith(".java")).sorted().toList(); }
    }

    /** Returns the errors, one text each; empty when it compiled. */
    public static List<String> compile(List<Path> sources, Path classes, String classpath, int release, List<Path> sourcePath) throws IOException {
        Files.createDirectories(classes);
        var found = new DiagnosticCollector<JavaFileObject>();
        var options = new ArrayList<>(List.of("-d", classes.toString(), "-cp", classpath, "--release", String.valueOf(release), "-nowarn", "-proc:none", "-Xmaxerrs", "200"));
        if (sourcePath != null) options.addAll(List.of("-sourcepath", sourcePath.stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator))));
        var javac = ToolProvider.getSystemJavaCompiler();
        try (var files = javac.getStandardFileManager(found, null, StandardCharsets.UTF_8)) {
            javac.getTask(null, files, found, options, null, files.getJavaFileObjectsFromPaths(sources)).call();
        }
        return found.getDiagnostics().stream().filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
                .map(d -> (d.getSource() == null ? "" : Path.of(d.getSource().toUri()).getFileName() + ":" + d.getLineNumber() + ": ") + d.getMessage(Locale.ROOT)).toList();
    }
}
