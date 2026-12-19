package teavmfans.ts2jso.check;

import module java.base;
import org.teavm.backend.javascript.JSModuleType;
import org.teavm.tooling.*;
import org.teavm.vm.TeaVMOptimizationLevel;

/** TeaVM, in process: one main class to one ES module. */
final class TeaVmBuild {
    private TeaVmBuild() {}

    /** Returns the errors; empty when it compiled. */
    static List<String> compile(String mainClass, List<Path> classes, Path folder, String file) throws Exception {
        var errors = new ArrayList<String>();
        var path = Stream.concat(classes.stream(), Arrays.stream(System.getProperty("java.class.path").split(File.pathSeparator)).map(Path::of)).map(Path::toFile).toList();
        var urls = new ArrayList<URL>();
        for (var f : classes) urls.add(f.toUri().toURL());
        try (var loader = new URLClassLoader(urls.toArray(URL[]::new), TeaVmBuild.class.getClassLoader())) {
            var tool = new TeaVMTool();
            tool.setLog(new EmptyTeaVMToolLog());
            tool.setClassLoader(loader);
            tool.setClassPath(path);
            tool.setTargetType(TeaVMTargetType.JAVASCRIPT);
            tool.setJsModuleType(JSModuleType.ES2015);
            tool.setAsyncEnabled(true);
            tool.setObfuscated(false);
            tool.setOptimizationLevel(TeaVMOptimizationLevel.SIMPLE);
            tool.setMainClass(mainClass);
            tool.setTargetDirectory(folder.toFile());
            tool.setTargetFileName(file);
            tool.generate();
            TeaVMProblemRenderer.render(tool.getDependencyInfo().getCallGraph(), tool.getProblemProvider()).stream()
                    .map(p -> p.getText() + p.getStackTrace().lines().filter(l -> !l.isBlank()).limit(2).collect(Collectors.joining(" ", " ", ""))).forEach(errors::add);
        }
        return errors;
    }
}
