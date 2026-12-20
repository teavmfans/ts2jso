package teavmfans.ts2jso.map;

import module java.base;
import org.junit.jupiter.api.*;
import teavmfans.ts2jso.scope.*;

import static org.junit.jupiter.api.Assertions.*;

/** A package whose declarations are in several files. */
class FilesTest {
    static Gen g;

    static Path file(String name) {
        try { return Path.of(FilesTest.class.getResource(name).toURI()); } catch (URISyntaxException e) { throw new IllegalArgumentException(e); }
    }

    @BeforeAll
    static void generate() throws IOException {
        var decls = Bundle.read("my-lib", file("files/index.d.ts"), Map.of("other/observable", file("other/observable.d.ts")));
        g = new Gen(_ -> {}, List.of(new Library("my-lib", "t", "my-lib", true, decls)));
    }

    @Test
    void aClassHasTheNameItIsHandedOutUnder() {
        g.has("List", "@JSClass\n@JSModule(\"my-lib\")", "public class List<T extends JSObject> extends Observable");
        assertNotNull(g.line("YList.first"), "ids have the name of the declaration");
    }

    @Test
    void theSameNameInTwoFilesIsTwoThings() {
        g.has("List", "List(Options options)");
        g.has("Options", "double size()");
        g.has("Options$1", "boolean bold()");
        g.has("List", "Text text(Options$1 options)");
    }

    @Test
    void thePackagesTextIsNotTheBrowsersText() {
        g.has("Text", "Options$1 options()");
        g.has("ID", "import org.teavm.jso.dom.xml.Text;", "Text node()");
        g.hasNot("List", "org.teavm.jso.dom.xml.Text");
    }

    @Test
    void anImportInsideATypeIsFollowed() {
        g.has("List", "ID id()");
        g.has("MyLib", "List<JSString> make(ID n)");
        assertEquals(List.of(), g.line("YList.id").reasons());
    }

    @Test
    void whatIsOnlyNeededInsideIsNotAValue() {
        assertEquals(List.of("not-exported"), g.line("ID").reasons());
        assertEquals(List.of("not-exported"), g.line("Hidden").reasons(), "export type");
        assertEquals(List.of("not-exported"), g.line("Observable").reasons());
    }

    @Test
    void whatNobodyNeedsIsLeftOut() {
        assertTrue(g.report.lines().stream().noneMatch(l -> l.id().contains("NeverHandedOut") || l.id().contains("unrelated") || l.id().contains("Both")));
    }

    @Test
    void aWholeFileCanBeANamespace() {
        g.has("Tools", "@JSClass(name = \"tools\")", "@JSModule(\"my-lib\")", "boolean compare(ID a, ID b)");
        g.has("tools.Tool", "String name()");
        g.has("Tool", "double weight()");
    }

    @Test
    void theBaseOfAnotherPackageGivesItsMethods() { g.has("Observable", "public native void on(String name);"); }

    @Test
    void aMissingFileIsNamed() {
        var e = assertThrows(IllegalArgumentException.class, () -> Bundle.read("my-lib", file("files-broken/index.d.ts"), Map.of()));
        assertEquals("my-lib: index.d.ts imports ./nowhere.js, and there is no such declaration file", e.getMessage());
    }

    @Test
    void aPackageInOneFileStaysAsItIs() throws IOException {
        var f = file("my-state.d.ts");
        assertEquals(teavmfans.ts2jso.parse.DtsParser.parse(f).decls(), Bundle.read("my-state", f, Map.of()));
    }
}
