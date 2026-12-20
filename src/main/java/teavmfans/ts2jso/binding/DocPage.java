package teavmfans.ts2jso.binding;

import module java.base;

/** The one page of a binding's javadoc jar. Maven Central wants such a jar; as HTML the comments of a large library are ten times the size of everything else. */
final class DocPage {
    static final String FILE = "target/generated-docs/index.html";

    private DocPage() {}

    static String text(Binding b) throws IOException {
        var c = b.config();
        var packages = new ArrayList<String>();
        for (var p : c.packages()) packages.add("<a href=\"" + home(p) + "\">" + p.npm() + " " + p.version() + "</a>");
        try (var in = DocPage.class.getResourceAsStream("/teavmfans/ts2jso/doc-page.html.txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n").replace("@artifact@", c.artifact()).replace("@version@", b.version())
                    .replace("@folder@", b.dir().getFileName().toString()).replace("@packages@", String.join(" and ", packages));
        }
    }

    static String home(NpmPackage p) { return "https://www.npmjs.com/package/" + p.npm() + "/v/" + p.version(); }
}
