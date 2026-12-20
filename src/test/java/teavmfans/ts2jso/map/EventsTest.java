package teavmfans.ts2jso.map;

import module java.base;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Events that are told apart by a string. */
class EventsTest {
    static final String SOURCE = "export type DocEvents = { update: (data: string, doc: Doc) => void; 'sub-docs': (n: number) => void };\n"
            + "export declare class Emitter<E> { on(name: string, f: any): void; off(name: string, f: any): void; toString(): any; }\n"
            + "export declare class Doc extends Emitter<DocEvents> { observe(f: (a: string) => void): void; unobserve(f: (a: string) => void): void; }\n"
            + "export declare class Undo extends Emitter<{ added: (step: number) => void }> {}";

    static Gen g = new Gen(p -> {
        p.type("Doc").events("DocEvents", "on", "off");
        p.type("Undo").events("UndoE", "on");
        p.member("Doc.unobserve").sameCallbacksAs("observe");
    }, "my-lib", SOURCE);

    @Test
    void eachEventHasItsOwnMethodAndListener() {
        g.has("Doc", "public void onUpdate(DocEventsUpdate update) { Js.call(this, \"on\", Js.of(\"update\"), Functions.of(update)); }", "void offUpdate(DocEventsUpdate update)", "void onSubDocs(DocEventsSubDocs sub_docs)");
        g.has("DocEventsUpdate", "void call(String data, Doc doc);");
        assertEquals(List.of(), g.line("Doc.on(\"update\")").reasons());
    }

    @Test
    void aListWithoutANameWorksToo() { g.has("Undo", "void onAdded(UndoEAdded added)"); }

    @Test
    void aListenerThatWasGivenCanBeTakenAway() { g.has("Doc", "void observe(DocObserveF f)", "void unobserve(DocObserveF f)"); }

    @Test
    void javasToStringIsNotReplaced() { g.hasNot("Emitter", "toString"); }

    @Test
    void aListThatDoesNotExistIsNamed() {
        var e = assertThrows(IllegalArgumentException.class, () -> new Gen(p -> p.type("Doc").events("Nothing", "on"), "my-lib", SOURCE));
        assertEquals("patch: events of my-lib#Doc: there is no type Nothing", e.getMessage());
    }
}
