package teavmfans.ts2jso.curate;

import module java.base;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import teavmfans.ts2jso.map.Gen;
import teavmfans.ts2jso.patch.*;
import teavmfans.ts2jso.scope.*;

import static org.junit.jupiter.api.Assertions.*;

/** What the prompt shows an agent has to be true: every example is run, and the reference names every word there is. */
class ExamplesTest {
    @TempDir Path temp;

    static String block(String text, String language) {
        var m = Pattern.compile("```" + language + "\n(.*?)```", Pattern.DOTALL).matcher(text);
        assertTrue(m.find(), () -> "no " + language + " block in\n" + text);
        return m.group(1);
    }

    @TestFactory Stream<DynamicTest> everyExampleDoesWhatItSays() {
        return Examples.ALL.stream().map(name -> DynamicTest.dynamicTest(name, () -> {
            var text = Examples.text(name);
            var folder = Files.createDirectories(temp.resolve(name).resolve("patch"));
            Files.writeString(folder.resolve("Patch.java"), "import teavmfans.ts2jso.patch.*;\npublic final class Patch implements LibraryPatch { public void apply(Patcher p) {\n" + block(text, "java") + "} }\n");
            var rules = PatchLoader.load(folder, temp.resolve(name).resolve("classes"), new Ids(List.of(Library.of("t", List.of()))));
            var g = new Gen(block(text, "ts"), rules);
            assertEquals(List.of(), g.rules.stale());
            for (var line : block(text, "text").lines().toList()) {
                var type = line.substring(0, line.indexOf(": "));
                var java = g.java.get(type);
                assertNotNull(java, () -> "no " + type + " in " + g.java.keySet());
                assertTrue(java.contains(line.substring(type.length() + 2)), () -> "missing: " + line + "\nin:\n" + java);
            }
        }));
    }

    @Test void theReferenceNamesEveryWord() {
        var reference = Examples.resource("/teavmfans/ts2jso/patch-reference.md");
        for (var c : List.of(TypePatch.class, MemberPatch.class, UnionPatch.class))
            for (var m : c.getDeclaredMethods()) if (Modifier.isPublic(m.getModifiers())) assertTrue(reference.contains("`." + m.getName() + "("), () -> c.getSimpleName() + "." + m.getName() + " is not in the reference");
        for (var word : List.of("p.type(", "p.member(", "p.union(", "p.wholeNumbers(", "p.afterParse(", "p.afterModel(")) assertTrue(reference.contains(word), word);
    }
}
