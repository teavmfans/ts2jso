package teavmfans.ts2jso.binding;

import module java.base;
import module java.net.http;
import com.fasterxml.jackson.databind.JsonNode;

/** npm packages by exact version, checked against npm's own hash and kept in ~/teavmfans/ts2jso/npm. */
public final class Npm {
    public static final Path CACHE = Path.of(System.getProperty("user.home"), "teavmfans", "ts2jso", "npm");
    static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20)).build();

    private Npm() {}

    /** A package on disk: its folder and the hash it was checked against. */
    public record Pack(Path folder, String integrity) {}

    public static Pack get(String name, String version, String expected) throws IOException {
        var base = CACHE.resolve(name.replace('/', '+') + "-" + version);
        var tgz = Path.of(base + ".tgz");
        var integrityFile = Path.of(base + ".integrity");
        if (!Files.exists(tgz) || !Files.exists(integrityFile)) {
            var dist = Json.tree(new String(fetch("https://registry.npmjs.org/" + name.replace("/", "%2f") + "/" + version), StandardCharsets.UTF_8)).path("dist");
            Files.createDirectories(CACHE);
            Files.write(tgz, fetch(dist.path("tarball").asText()));
            Files.writeString(integrityFile, dist.path("integrity").asText());
        }
        var integrity = Files.readString(integrityFile);
        var actual = "sha512-" + Base64.getEncoder().encodeToString(Digest.of("SHA-512", Files.readAllBytes(tgz)));
        if (!integrity.equals(actual)) throw new IOException("npm package damaged: " + tgz + " is " + actual + ", npm says " + integrity);
        if (expected != null && !expected.equals(actual)) throw new IOException(name + " " + version + " is not the file the lock names: " + actual + " instead of " + expected);
        if (!Files.isDirectory(base)) unpack(tgz, base);
        return new Pack(base, integrity);
    }

    /** A package as npm describes it, for a new binding: {@code name} for the latest version or {@code name@version}. */
    public static NpmPackage describe(String spec) throws IOException {
        var at = spec.lastIndexOf('@');
        var name = at > 0 ? spec.substring(0, at) : spec;
        var about = Json.tree(new String(fetch("https://registry.npmjs.org/" + name.replace("/", "%2f") + "/" + (at > 0 ? spec.substring(at + 1) : "latest")), StandardCharsets.UTF_8));
        var types = types(about, ".");
        if (types == null) throw new IOException(name + " says nowhere in its package.json where its TypeScript declarations are");
        return new NpmPackage().npm(name).version(about.path("version").asText()).types(types).pkg("teavmfans.ts." + part(name));
    }

    /** The declaration file of one module of a package on disk: {@code .} for the package itself, {@code ./observable} for another. */
    static String types(Path folder, String module) throws IOException {
        var found = types(Json.tree(Files.readString(folder.resolve("package.json"))), module);
        if (found != null) return found;
        var plain = module.equals(".") ? "index.d.ts" : module.substring(2) + ".d.ts";
        if (!Files.exists(folder.resolve(plain))) throw new IOException("no TypeScript declarations for " + module + " in " + folder.getFileName());
        return plain;
    }

    static String types(JsonNode about, String module) {
        var exports = about.path("exports");
        var found = module.equals(".") ? about.path("types").asText(about.path("typings").asText(null)) : null;
        if (found == null) found = typesIn(exports.path(module));
        if (found == null && module.equals(".") && exports.properties().stream().noneMatch(e -> e.getKey().startsWith("."))) found = typesIn(exports);
        return found == null ? null : found.replaceFirst("^\\./", "");
    }

    /** An entry under "exports" is a file, or a choice by how the module is loaded, and that again. */
    static String typesIn(JsonNode n) {
        if (n.isTextual()) return n.asText().matches(".*\\.d\\.[cm]?ts") ? n.asText() : null;
        return Stream.concat(Stream.of("types", "import", "default"), n.properties().stream().map(Map.Entry::getKey)).filter(n::has).map(k -> typesIn(n.get(k))).filter(Objects::nonNull).findFirst().orElse(null);
    }

    /** A package name as part of a Java or Maven name. */
    public static String part(String npm) { return npm.replaceAll("[^A-Za-z0-9]+", "_").replaceAll("^_+|_+$", "").toLowerCase(); }

    /** The package a module name belongs to: {@code @scope/name/sub/path} is in {@code @scope/name}. */
    static String packageOf(String module) {
        var parts = module.split("/");
        return module.startsWith("@") && parts.length > 1 ? parts[0] + "/" + parts[1] : parts[0];
    }

    static String latest(String name) throws IOException {
        return Json.tree(new String(fetch("https://registry.npmjs.org/" + name.replace("/", "%2f") + "/latest"), StandardCharsets.UTF_8)).path("version").asText();
    }

    /** What a package says it needs when it runs: names and version ranges. */
    public static SortedMap<String, String> dependencies(Path folder) throws IOException {
        var out = new TreeMap<String, String>();
        Json.tree(Files.readString(folder.resolve("package.json"))).path("dependencies").properties().forEach(e -> out.put(e.getKey(), e.getValue().asText()));
        return out;
    }

    /** Tries again a few times when the connection fails; an answer, also a bad one, counts. */
    static byte[] fetch(String url) throws IOException {
        for (var i = 1; ; i++) {
            try { return fetchOnce(url); } catch (ConnectException | HttpTimeoutException e) {
                if (i == 4) throw new IOException("no connection to " + URI.create(url).getHost() + " after " + i + " tries", e);
                LockSupport.parkNanos(TimeUnit.SECONDS.toNanos(2L * i));
            }
        }
    }

    static byte[] fetchOnce(String url) throws IOException {
        try {
            var r = HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(5)).build(), HttpResponse.BodyHandlers.ofByteArray());
            if (r.statusCode() != 200) throw new IOException(url + " answered " + r.statusCode());
            return r.body();
        } catch (InterruptedException e) {
            throw new InterruptedIOException(url);
        }
    }

    /** A tar file is 512-byte blocks: a header with name, size and type, then the content. */
    static void unpack(Path tgz, Path into) throws IOException {
        var temp = Files.createTempDirectory(CACHE, "unpack");
        try (var in = new GZIPInputStream(Files.newInputStream(tgz))) {
            for (var h = in.readNBytes(512); h.length == 512 && h[0] != 0; h = in.readNBytes(512)) {
                var prefix = text(h, 345, 155);
                var name = (prefix.isEmpty() ? "" : prefix + "/") + text(h, 0, 100);
                var size = Long.parseLong(text(h, 124, 12).trim(), 8);
                var data = in.readNBytes((int) size);
                in.skipNBytes((512 - size % 512) % 512);
                var target = temp.resolve(name.contains("/") ? name.substring(name.indexOf('/') + 1) : name).normalize();
                if (!target.startsWith(temp)) throw new IOException("path outside the package: " + name);
                if (h[156] != '0' && h[156] != 0) continue;
                Files.createDirectories(target.getParent());
                Files.write(target, data);
            }
        }
        Files.move(temp, into);
    }

    static String text(byte[] h, int at, int length) {
        var end = at;
        while (end < at + length && h[end] != 0) end++;
        return new String(h, at, end - at, StandardCharsets.UTF_8);
    }
}
