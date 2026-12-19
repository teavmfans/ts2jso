package teavmfans.ts2jso.map;

import module java.base;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UnionsTest {
    @Test void primitivesAreToldApartByTypeof() {
        var g = Gen.of("type Id = string | number; interface A { id: Id }");
        g.has("Id", "public sealed interface Id extends JSUnion", "record Str(String value)", "record Num(double value)", "if (Is.string(js)) return new Str(Js.str(js));", "throw Is.unexpected(\"Id\", js);");
        g.has("A", "default Id id() { return Id.from(Js.get(this, \"id\")); }");
    }

    @Test void theDiscriminantComesFromTheDeclarations() {
        Gen.of("interface Circle { shape: 'c'; r: number } interface Square { shape: 's'; w: number } type Any = Circle | Square; interface A { any: Any }")
                .has("Any", "Is.tagged(js, \"shape\", \"c\")) return new OfCircle((Circle) js)", "Is.tagged(js, \"shape\", \"s\")");
    }

    @Test void namelessMembersAreCalledAfterTheirTag() {
        var g = Gen.of("type R = { ok: true; value: string } | { ok: false; error: string }; interface A { r: R }");
        g.has("R", "OfROkTrue", "OfROkFalse", "Is.tagged(js, \"ok\", true)");
        g.has("ROkFalse", "String error();");
    }

    @Test void theOneWithoutATestIsTheRest() {
        Gen.of("interface P { a: string } interface A { p: P | string | Date }").has("A", "default DateOrPOrString p()");
        Gen.of("interface P { a: string } interface A { p: P | string }").has("POrString", "return new OfP((P) js);\n    }");
    }

    @Test void noTestNoUnionType() {
        var g = Gen.of("interface P { a: string } interface Q { b: string } interface A { x(): P | Q }");
        g.has("A", "JSObject x();");
        assertEquals(List.of("union-no-test"), g.line("A.x").reasons());
    }

    @Test void aSubclassIsTestedBeforeItsParent() {
        var g = Gen.of("declare class Blob { constructor(); } declare class File extends Blob { constructor(); } interface A { b: Blob | File }");
        var text = g.java.get("BlobOrFile");
        assertTrue(text.indexOf("instanceof File") < text.indexOf("instanceof Blob"), text);
    }

    @Test void literalsAreConstants() {
        var g = Gen.of("type Where = 'eu' | 'us-east'; interface A { w?: Where }");
        g.has("Where", "EU = \"eu\"", "US_EAST = \"us-east\"");
        g.has("A", "default String w()");
    }

    @Test void aCallbackAnswersWithThePromise() {
        Gen.of("type H = (r: string) => void | Promise<void>; type F = () => string | Promise<string>;").has("H", "JSPromise<?> call(String r);");
        Gen.of("type F = () => Date | Promise<Date>;").has("F", "JSPromise<JSDate> call();");
    }
}
