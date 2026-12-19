package teavmfans.ts2jso.binding;

import module java.base;

/** The binding's pom.xml, from a template in resources. */
final class Pom {
    private Pom() {}

    static String text(Binding b) throws IOException {
        var c = b.config();
        var values = new TreeMap<String, String>();
        values.put("group", c.group());
        values.put("artifact", c.artifact());
        values.put("version", b.version());
        values.put("runtime", Binding.RUNTIME);
        values.put("description", c.description() == null ? "TeaVM bindings for the npm package " + c.npm() + ", generated from its TypeScript declarations" : c.description());
        values.put("npm", c.npm());
        values.put("npmVersion", c.version());
        values.put("integrity", String.valueOf(b.lock().integrity()));
        values.put("generator", Binding.VERSION);
        values.put("patch", String.valueOf(b.lock().patch()));
        values.put("generated", Binding.GENERATED);
        try (var in = Pom.class.getResourceAsStream("/teavmfans/ts2jso/binding-pom.xml")) {
            var text = new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
            for (var e : values.entrySet()) text = text.replace("@" + e.getKey() + "@", e.getValue().replace("&", "&amp;").replace("<", "&lt;"));
            return text;
        }
    }
}
