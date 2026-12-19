package teavmfans.ts2jso.patch;

import module java.base;
import org.junit.jupiter.api.Test;
import teavmfans.ts2jso.map.Gen;
import teavmfans.ts2jso.parse.DtsParser;

import static org.junit.jupiter.api.Assertions.*;

class PatchTest {
    static final String TS = "interface S<R = any> { state: number; wait(n: number): void; wait(s: string): void; r: R; run(f: Function): void } declare class K { constructor(); } interface U { k: K | string }";

    @Test void wordsChangeTheOutput() {
        var g = new Gen(TS, p -> {
            p.member("S.state").asInt();
            p.member("S.wait(string)").javaName("waitFor");
            p.type("S").keepTypeParams("R");
            p.type("K").noConstructor();
            p.member("S.run").type("(f: () => void) => void");
        });
        var s = g.java.get("S");
        assertTrue(s.contains("int state();") && s.contains("void waitFor(String s);") && s.contains("void wait_(double n);") && s.contains("interface S<R extends JSObject>") && s.contains("void run(SRunF f);"), s);
        assertFalse(g.java.get("KOrString").contains("instanceof"), g.java.get("KOrString"));
        assertEquals(List.of(), g.rules.stale());
    }

    @Test void aMemberCanHaveAnotherNameAtRunTime() {
        var g = new Gen("interface A { $public: string; m$(): void }", p -> { p.member("A.$public").javaName("key").runtimeName("public"); p.member("A.m$").runtimeName("m"); });
        assertTrue(g.java.get("A").contains("@JSProperty(\"public\") String key();") && g.java.get("A").contains("@JSMethod(\"m\") void m$();"), g.java.get("A"));
    }

    @Test void aLineThatMatchesNothingIsStale() {
        var g = new Gen(TS, p -> { p.member("S.gone").asInt(); p.type("S").keepTypeParams("R"); p.type("Nope").skip("x"); });
        assertEquals(List.of("asInt S.gone", "skip Nope"), g.rules.stale());
    }

    @Test void twoOverloadsNeverShareAnId() {
        var ts = "interface A { f(x: string): Date; f(x: string): number; f(x: number): void }";
        assertEquals(List.of("A.f(number)", "A.f(string)", "A.f(string): number"), new Gen(ts, p -> {}).report.lines().stream().map(l -> l.id()).filter(i -> i.startsWith("A.f")).sorted().toList());
        var g = new Gen(ts, p -> p.member("A.f(string): number").javaName("count"));
        assertTrue(g.java.get("A").contains("JSDate f(String x);") && g.java.get("A").contains("@JSMethod(\"f\") double count(String x);"), g.java.get("A"));
    }

    @Test void skippedIsReported() {
        var g = new Gen(TS, p -> p.member("S.r").skip("not wanted"));
        assertFalse(g.java.get("S").contains(" r()"));
        assertTrue(g.report.lines().stream().anyMatch(l -> l.id().equals("S.r") && l.status().equals("skipped") && l.reasons().equals(List.of("not wanted"))));
    }

    @Test void overridesReplaceByName() {
        var missing = new ArrayList<String>();
        var own = DtsParser.parse("a", "interface A { x: string } namespace N { interface B { y: string } interface C {} }").decls();
        var out = Overrides.apply(own, DtsParser.parse("b", "interface A { z: string } namespace N { interface B { w: string } } interface New {}").decls(), missing);
        assertEquals(List.of("New"), missing);
        assertTrue(out.toString().contains("name=z") && !out.toString().contains("name=x") && out.toString().contains("name=w") && !out.toString().contains("name=y") && out.toString().contains("name=C"), out::toString);
    }
}
