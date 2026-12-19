package teavmfans.ts2jso.binding;

import module java.base;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class VersionsTest {
    @TempDir Path dir;

    Binding binding(String npmVersion) throws IOException {
        if (!Files.exists(dir.resolve("binding.toml"))) Files.writeString(dir.resolve("binding.toml"), "npm = \"@acme/x\"\nversion = \"" + npmVersion + "\"\npackage = \"teavmfans.ts.acme_x\"\nartifact = \"teavmfans-ts-acme_x\"\n");
        return new Binding(dir);
    }

    static Binding made(Binding b, String output) { b.lock().output(output).checked(output); return b; }

    @Test void theRevisionGoesUpOnlyWhenTheContentChanges() throws IOException {
        var b = made(binding("1.2.3"), "aaa");
        assertEquals("1.2.3-1-SNAPSHOT", b.version());
        assertEquals("1.2.3-1", b.release().version());
        assertEquals("1.2.3-1", b.version());
        assertTrue(Files.readString(dir.resolve("pom.xml")).contains("<version>1.2.3-1</version>"));

        b = binding(null);
        assertEquals("1.2.3-1", b.version(), "read again from the lock file: the same content, the same version");
        made(b, "bbb");
        assertEquals("1.2.3-2-SNAPSHOT", b.version());
        b.release();
        assertEquals(List.of("1.2.3-1", "1.2.3-2"), b.lock().releases().stream().map(Release::version).toList());
    }

    @Test void aNewNpmVersionStartsAtOneAndKeepsTheOldReleases() throws IOException {
        made(binding("1.2.3"), "aaa").release();
        Binding.moveTo(dir, "1.3.0");
        var b = made(binding(null), "ccc");
        assertEquals("1.3.0-1-SNAPSHOT", b.version());
        b.release();
        assertEquals(List.of("1.2.3-1", "1.3.0-1"), b.lock().releases().stream().map(Release::version).toList());
    }

    @Test void whatHasNotPassedTheCheckIsNotReleased() throws IOException {
        var b = binding("1.0.0");
        b.lock().output("new").checked("old");
        assertTrue(b.obstacles().getFirst().contains("has not passed the whole check"));
    }
}
