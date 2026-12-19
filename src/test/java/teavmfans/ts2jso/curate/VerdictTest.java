package teavmfans.ts2jso.curate;

import module java.base;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import teavmfans.ts2jso.binding.Json;

import static org.junit.jupiter.api.Assertions.*;

/** The verdict on an AI step must be able to be no. */
class VerdictTest {
    @TempDir Path dir;

    static Task task() { return new Task().items(List.of("A.x", "A.y")).testsBefore(5).testsWanted(6); }

    @Test void acceptedOnlyWhenNothingIsOpenAndTheTestsAreThere() { assertEquals(List.of(), Curation.missing(task(), Set.of(), 6)); }

    @Test void refusedForEachReason() {
        assertEquals(List.of("still open: A.y"), Curation.missing(task(), Set.of("A.y"), 6));
        assertEquals(List.of("new open item: B.z"), Curation.missing(task(), Set.of("B.z"), 7));
        assertEquals(1, Curation.missing(task(), Set.of(), 5).size(), "settled, but no new test");
    }

    @Test void aRefusalGoesIntoThePromptForTheNextRound() throws IOException {
        var file = dir.resolve("2026-01-01-task.json");
        Files.writeString(Curation.prompt(file), "# the task\n");
        Curation.sendBack(file, task(), List.of("still open: A.y"));
        var prompt = Files.readString(Curation.prompt(file));
        assertTrue(prompt.startsWith("# the task\n") && prompt.contains("## Round 2: not accepted yet") && prompt.contains("- still open: A.y"), prompt);
        assertEquals(2, Json.read(file, Task.class).round());
    }
}
