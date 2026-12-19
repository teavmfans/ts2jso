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
        values.put("description", c.description() == null ? "TeaVM bindings for the npm package" + (c.together().isEmpty() ? " " : "s ") + c.packages().stream().map(NpmPackage::npm).collect(Collectors.joining(" and ")) + ", generated from " + (c.together().isEmpty() ? "its" : "their") + " TypeScript declarations" : c.description());
        values.put("npm", c.npm());
        values.put("npmVersion", c.version());
        values.put("integrity", String.valueOf(b.lock().integrity()));
        values.put("generator", Binding.VERSION);
        values.put("patch", String.valueOf(b.lock().patch()));
        values.put("generated", Binding.GENERATED);
        values.put("together", c.together().stream().map(p -> "\n        <ts2jso.npm.together." + Npm.part(p.npm()) + ">" + p.npm() + " " + p.version() + "</ts2jso.npm.together." + Npm.part(p.npm()) + ">").collect(Collectors.joining()));
        values.put("dependencies", b.directs().stream().map(d -> "\n        <dependency><groupId>" + d.config().group() + "</groupId><artifactId>" + d.config().artifact() + "</artifactId><version>" + d.version() + "</version></dependency>").collect(Collectors.joining()));
        try (var in = Pom.class.getResourceAsStream("/teavmfans/ts2jso/binding-pom.xml")) {
            var text = new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
            for (var e : values.entrySet()) text = text.replace("@" + e.getKey() + "@", e.getValue().startsWith("\n") ? e.getValue() : e.getValue().replace("&", "&amp;").replace("<", "&lt;"));
            return text;
        }
    }
}
