package teavmfans.ts2jso.map;

import module java.base;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MembersTest {
    @Test void requiredIsNativeOptionalGoesThroughTheHelper() {
        var g = Gen.of("interface A { name: string; size?: number; readonly id: string | null; go(): void; find(k: string): string | undefined }");
        g.has("A", "@JSProperty(\"name\") String name();", "@JSProperty(\"name\") void name(String value);", "default Double size() { return Js.num(Js.get(this, \"size\")); }",
                "@JSProperty(\"id\") String id();", "default String find(String k) { return Js.str(Js.call(this, \"find\", Js.of(k))); }");
        g.hasNot("A", "void id(String");
    }

    @Test void objectsOfPropertiesAreMadeWithCreateAndChain() {
        Gen.of("interface Init { method?: string; 'keep-alive'?: boolean }").has("Init", "static Init create()", "default Init method(String value) { Js.set(this, \"method\", Js.of(value)); return this; }",
                "default Init keep_alive(boolean value) { Js.set(this, \"keep-alive\"");
    }

    @Test void aChildChainsToItself() {
        Gen.of("interface P { a?: string } interface C extends P { b?: string }").has("C", "extends P", "static C create()", "default C b(String value)");
    }

    @Test void theBrowserClassPatternIsAClass() {
        var g = Gen.of("interface R { ok: boolean } declare var R: { prototype: R; new(body?: string): R; error(): R; readonly MAX: number };");
        g.has("R", "@JSClass\npublic class R implements JSObject", "public R() {}", "public R(String body) {}", "public static native R error();", "@JSProperty(\"MAX\") public static native double MAX();");
    }

    @Test void optionalParametersAndSmallUnionsAreOverloads() {
        Gen.of("declare class S { send(data: string | ArrayBuffer, n?: number): void }").has("S", "void send(String data);", "void send(ArrayBuffer data);", "void send(String data, double n);", "void send(ArrayBuffer data, double n);");
    }

    @Test void overloadsNamedByAStringBecomeMethods() {
        var g = Gen.of("interface K { get(k: string, type: 'text'): Promise<string>; get(k: string, type: 'bytes'): Promise<ArrayBuffer> }");
        g.has("K", "default JSPromise<JSString> getText(String k) { return Js.call(this, \"get\", Js.of(k), Js.of(\"text\")); }", "JSPromise<ArrayBuffer> getBytes(String k)");
    }

    @Test void finalMethodsOfObjectAndKeywordsAreRenamed() {
        Gen.of("interface A { wait(ms: number): void; default: string; delete(k: string): void }").has("A", "@JSMethod(\"wait\") void wait_(double ms);", "@JSProperty(\"default\") String default_();", "void delete(String k);");
    }

    @Test void aParameterOfAnythingTakesAnyArgument() {
        Gen.of("interface A { waitUntil(p: Promise<any>): void; all(): Promise<any> }").has("A", "void waitUntil(JSPromise<?> p);", "JSPromise<JSObject> all();");
    }

    @Test void callbacksOfOneShapeAreOneType() {
        var g = Gen.of("declare function later(f: (...a: any[]) => void): number; declare function later<A>(f: (...a: A[]) => void, n: number): number;");
        g.has("Globals", "double later(LaterF f);", "double later(LaterF f, double n);");
        assertFalse(g.java.containsKey("LaterF2"));
    }

    @Test void defaultsOfTypeParametersTakeTheirPlace() {
        var g = Gen.of("interface Q<T, U = string> { a: T; b: Promise<U> } declare function q(): Q<Date>;");
        g.has("Q", "interface Q<T extends JSObject>", "T a();", "JSPromise<JSString> b();");
        g.has("Globals", "Q<JSDate> q();");
    }

    @Test void namespacesAndModules() {
        var g = Gen.of("declare namespace N { class C { constructor(); } function f(): C } declare module 'x:y' { export class D { constructor(); } export function h(): D }");
        g.has("n.C", "@JSClass(name = \"N.C\")");
        g.has("N", "@JSClass\npublic abstract class N" .replace("@JSClass\n", ""), "public static native C f();");
        g.has("x_y.D", "@JSModule(\"x:y\")");
        g.has("XY", "@JSModule(\"x:y\")", "@JSTopLevel public static native D h();");
    }

    @Test void anInheritedHelperIsNotRepeated() {
        var g = Gen.of("interface A { x?: string; m(): void } interface B extends A { x?: string; n(): void }");
        g.hasNot("B", "String x()");
    }

    @Test void theSameInputGivesTheSameOutput() {
        var text = "type U = { k: 'a'; p: { q: number } } | { k: 'b' }; interface A { f(x: string | U, y: { z: string }): U }";
        assertEquals(Gen.of(text).java, Gen.of(text).java);
    }

    @Test
    void optionsOfAParentChainAsTheChild() {
        var g = Gen.of("interface Rule { priority?: number }\ninterface TagRule extends Rule { tag: string }");
        g.has("TagRule", "default TagRule priority(double value) { Js.set(this, \"priority\", Js.of(value)); return this; }", "default TagRule tag(String value)");
    }
}
