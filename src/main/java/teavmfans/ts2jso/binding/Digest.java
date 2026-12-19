package teavmfans.ts2jso.binding;

import module java.base;

public final class Digest {
    private Digest() {}

    static byte[] of(String algorithm, byte[] data) {
        try { return MessageDigest.getInstance(algorithm).digest(data); } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    /** One hash over named texts, in the order of their names. */
    public static String sha256(SortedMap<String, String> files) {
        var all = new StringBuilder();
        files.forEach((name, text) -> all.append(name).append('\0').append(text.replace("\r\n", "\n")).append('\0'));
        return HexFormat.of().formatHex(of("SHA-256", all.toString().getBytes(StandardCharsets.UTF_8)));
    }

    /** The files under some folders by relative name; missing folders count as empty. */
    public static SortedMap<String, String> read(Path base, String... folders) throws IOException {
        var out = new TreeMap<String, String>();
        for (var f : folders) {
            if (!Files.isDirectory(base.resolve(f))) continue;
            try (var s = Files.walk(base.resolve(f))) {
                for (var p : s.filter(Files::isRegularFile).toList()) out.put(base.relativize(p).toString().replace('\\', '/'), Files.readString(p));
            }
        }
        return out;
    }
}
