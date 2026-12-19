package teavmfans.ts2jso.check;

import module java.base;

/** Finds the tests of a binding ({@code public static void} methods of classes named ...Test) and writes the program that runs them. */
final class TestMain {
    static final String PKG = "teavmfans.ts2jso.generated", MAIN = PKG + ".TestMain";

    private TestMain() {}

    /** @param state the parameter a test may take: the Durable Object state it runs in */
    record Found(String owner, String name, String state) {}

    static List<Found> find(Path classes, String classpath) throws IOException {
        var out = new ArrayList<Found>();
        var urls = new ArrayList<URL>(List.of(classes.toUri().toURL()));
        for (var p : classpath.split(File.pathSeparator)) urls.add(Path.of(p).toUri().toURL());
        try (var loader = new URLClassLoader(urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader()); var files = Files.walk(classes)) {
            for (var f : files.filter(p -> p.toString().endsWith("Test.class")).sorted().toList()) {
                var c = loader.loadClass(classes.relativize(f).toString().replace(".class", "").replace(File.separatorChar, '.'));
                Arrays.stream(c.getDeclaredMethods()).filter(m -> Modifier.isStatic(m.getModifiers()) && Modifier.isPublic(m.getModifiers()) && m.getReturnType() == void.class && m.getParameterCount() < 2 && !m.getName().equals("main"))
                        .sorted(Comparator.comparing(Method::getName)).forEach(m -> out.add(new Found(c.getName(), m.getName(), m.getParameterCount() == 0 ? null : m.getParameterTypes()[0].getName())));
            }
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    static String source(List<Found> tests) {
        var calls = tests.stream().map(t -> "            one(out, \"" + t.owner + "." + t.name + "\", () -> " + t.owner + "." + t.name + "(" + (t.state == null ? "" : "(" + t.state + ") state") + "));\n").collect(Collectors.joining());
        try (var in = TestMain.class.getResourceAsStream("/teavmfans/ts2jso/TestMain.java.txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("//@calls@", calls);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
