package teavmfans.ts2jso.check;

import module java.base;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import teavmfans.ts2jso.map.Generator;
import teavmfans.ts2jso.model.*;
import teavmfans.ts2jso.parse.DtsParser;
import teavmfans.ts2jso.patch.Rules;
import teavmfans.ts2jso.print.JavaPrinter;

import static org.junit.jupiter.api.Assertions.*;

/** The check must notice what TeaVM refuses although javac takes it. */
class ProbeTest {
    @TempDir Path temp;

    List<String> teaVm(Consumer<List<JDecl>> change) throws Exception {
        var decls = new Generator("t", DtsParser.parse("a", "interface A { x?: string; m(): void } interface B extends A { n(f: (s: string) => void): void } type U = string | A; interface C { u: U; f: ((n: number) => void) | string }").decls(), new Rules()).run();
        change.accept(decls);
        var all = new TreeMap<String, String>();
        decls.forEach(d -> all.put(d.fullName().replace('.', '/') + ".java", JavaPrinter.print(d)));
        all.putAll(new Probe().sources(decls));
        for (var e : all.entrySet()) Check.write(temp.resolve("java").resolve(e.getKey()), e.getValue());
        assertEquals(List.of(), JavaBuild.compile(JavaBuild.sources(temp.resolve("java")), temp.resolve("classes"), System.getProperty("java.class.path"), 21, null));
        return TeaVmBuild.compile(Probe.MAIN, List.of(temp.resolve("classes")), temp, "probe.js");
    }

    @Test void acceptsWhatTheGeneratorMakes() throws Exception { assertEquals(List.of(), teaVm(_ -> {})); }

    @Test void refusesAHelperOverAnInheritedHelper() throws Exception {
        var errors = teaVm(decls -> decls.stream().filter(d -> d.name().equals("B")).findFirst().orElseThrow().methods()
                .add(new JMethod().kind(MethodKind.GLUE).name("x").jsName("x").returns(JType.STRING).body("return null;")));
        assertEquals(1, errors.size(), errors::toString);
        assertTrue(errors.getFirst().contains("final method"), errors::toString);
    }
}
