package teavmfans.ts2jso.map;

import module java.base;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** A package is a module, and packages import each other. */
class PackagesTest {
    static final String MODEL = text("my-model.d.ts"), STATE = text("my-state.d.ts");

    static String text(String name) {
        try (var in = PackagesTest.class.getResourceAsStream(name)) { return new String(in.readAllBytes(), StandardCharsets.UTF_8); } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    @Test
    void aPackageIsAModuleAndItsNameIsNotRepeatedInJava() {
        var g = Gen.packages("my-model", MODEL);
        g.has("Node", "package t;", "@JSClass\n@JSModule(\"my-model\")\npublic class Node", "Node, line 1 of the TypeScript declarations");
        g.has("MyModel", "@JSModule(\"my-model\")", "parse(");
        assertEquals(List.of(), g.line("Node.eq").reasons());
        assertEquals("eq(other: Node) => boolean", g.line("Node.eq").ts());
    }

    @Test
    void theBrowsersNodeIsNotThePackagesNode() {
        var g = Gen.packages("my-model", MODEL);
        g.has("MyModel", "import org.teavm.jso.dom.xml.Node;");
        g.has("Node", "public native boolean eq(Node other);");
        g.hasNot("Node", "org.teavm.jso.dom");
    }

    @Test
    void aClassThePackageKeepsToItselfCannotBeMade() {
        var g = Gen.packages("my-model", MODEL);
        g.has("Hidden", "@JSClass(transparent = true)", "public abstract class Hidden");
        assertEquals(List.of("not-exported"), g.line("Hidden").reasons());
    }

    @Test
    void aDefaultExportKeepsItsOwnNameInJava() {
        var g = Gen.packages("orderedmap", "declare class OrderedMap<T = any> { get(key: string): T | undefined; }\nexport default OrderedMap");
        g.has("OrderedMap", "@JSClass(name = \"default\")", "@JSModule(\"orderedmap\")");
    }

    @Test
    void anImportedTypeIsTheOneOfTheOtherBinding() {
        var g = Gen.packages("my-model", MODEL, "my-state", STATE);
        g.has("State", "import my_model.Node;", "public native Node doc();", "public native Node with(JSRecord<?> attrs);");
        g.has("Doc", "public class Doc extends Node", "@JSModule(\"my-state\")");
        assertEquals(List.of(), g.line("State.doc").reasons());
        assertFalse(g.report.lines().stream().anyMatch(l -> l.id().contains("Node.")), "the other binding's report is its own");
    }

    @Test
    void theOtherBindingComesOutAsInItsOwnRun() {
        var alone = Gen.packages("my-model", MODEL);
        var read = Gen.packages("my-model", MODEL, "my-state", "import { Node, parse } from 'my-model';\nexport declare function f(n: Node | string, g: (n: Node) => void): typeof parse;");
        alone.java.forEach((name, text) -> assertEquals(text.replace("package t;", "package my_model;").replace("{t.", "{my_model."), read.java.get("my_model." + name), name));
    }

    @Test
    void whatComesFromAPackageWithoutABindingIsAPlainObject() {
        var g = Gen.packages("my-state", "import { Node } from 'nowhere';\nexport interface S { node: Node }");
        g.has("S", "JSObject node();");
        assertEquals(List.of("unresolved:nowhere#Node"), g.line("S.node").reasons());
    }

    @Test
    void aPackagePassesOnWhatItImports() {
        var g = Gen.packages("my-model", MODEL, "my-all", "export { Node as N } from 'my-model';\nexport * from 'my-model';", "my-app", "import { N, Node } from 'my-all';\nexport declare const a: N, b: Node;");
        g.has("MyApp", "import my_model.Node;", "Node a()", "Node b()");
    }

    @Test
    void anEmptyAdditionToABrowserTypeChangesNothing() {
        var g = Gen.packages("my-view", "declare global { interface Node {} }\nexport interface V { at(pos: number): InstanceType<typeof window.Node> | null; }");
        g.has("V", "import org.teavm.jso.dom.xml.Node;", "Node at(double pos);");
        assertNull(g.java.get("Node"));
    }

    @Test
    void nodesOfADocumentCanBeToldFromOtherObjects() {
        var g = Gen.packages("my-model", "export type Spec = Element | { dom: Element } | readonly [string, ...any[]];");
        g.has("Spec", "record OfElement(Element value)", "record OfSpecDom(SpecDom value)", "Is.element(js)", "Is.array(js)");
    }

    @Test
    void aPatchNamesTheTypesOfItsOwnPackageWithoutThePackage() {
        var g = new Gen(p -> {
            p.member("Node.child").type("(index: number) => Node");
            p.member("Node.child(number)").accept("x");
        }, "my-model", MODEL);
        g.has("Node", "public native Node child(double index);");
        assertEquals(List.of("accept my-model#Node.child(number)"), g.rules.stale());
    }

    @Test
    void aPrivateConstructorStaysPrivate() {
        var g = Gen.packages("my-map", "export declare class M { private constructor(content: string); static from(x: string): M; }");
        g.has("M", "protected M() {}");
        g.hasNot("M", "public M(");
    }

    @Test
    void aCallbackInsideARecordHasAConversion() {
        var g = Gen.packages("my-map", "export declare class M { f: { [name: string]: (n: number) => void } & { readonly [key in any]: (n: number) => void }; }");
        g.has("M", "JSRecord<JSFunction> f()");
        g.has("Functions", "of(MF f)");
    }

    @Test
    void wholeNumbersAreIntButForTheExceptions() {
        var text = "export declare class P { size: number; at?: number; time: number; child(i: number, more?: number | null): number | null; each(f: (n: number) => number): void; static of(...n: number[]): P; box(): { left: number } }";
        var g = new Gen(p -> { p.wholeNumbers(); p.member("P.time").fractions(); p.type("PBox").fractions(); }, "my-model", text);
        g.has("P", "int size()", "Integer at()", "double time()", "Integer child(int i)", "Integer child(int i, int more)", "of(double... n)");
        g.has("PEachF", "int call(int n);");
        g.has("PBox", "double left()");
        Gen.packages("my-model", text).has("P", "double size()");
    }

    @Test
    void aMethodThatAnswersWithItselfAnswersWithTheSubclass() {
        var g = Gen.packages("my-model", "export declare abstract class A { abstract go(): void; add(n: number): this; }", "my-state", "import { A } from 'my-model';\nexport declare class B extends A { go(): void; }");
        g.has("B", "public native B add(double n);");
        g.has("my_model.A", "public native A add(double n);", "public native void go();");
    }

    @Test
    void whatACallerLeavesOutIsNullInACallback() {
        var g = Gen.packages("my-model", "export type Command = (state: string, dispatch?: (n: number) => void) => boolean;\nexport declare class K { run(c: Command): void; plain(f: (n: number) => void): void; }");
        g.has("Command", "boolean call(String state, CommandDispatch dispatch);");
        g.has("K", "public void run(Command c) { Js.call(this, \"run\", Functions.of(c)); }", "public native void plain(KPlainF f);");
        g.has("Functions", "i < 2 || i < arguments.length");
        assertEquals(List.of(), g.line("Command").reasons());
    }

    @Test
    void aListOfAnyPluginsTakesOnesOfAnyType() {
        var g = new Gen(p -> p.type("P").keepTypeParams("T"), "my-model", "export declare class P<T = any> { get(): T; }\nexport interface O { plugins?: readonly P[]; one?: P; }");
        g.has("O", "O plugins(JSArrayReader<? extends P<?>> value)", "JSArrayReader<P<JSObject>> plugins()", "O one(P<?> value)");
    }

    @Test
    void aDeclaredUnionKeepsItsNameBesideAFunction() {
        var g = Gen.packages("my-model", "export type Make = (() => void) | Element;\nexport declare class V { constructor(place: Element | ((e: Element) => void) | { mount: Element }); }");
        g.has("Make", "public sealed interface Make", "record OfMakeFunction(MakeFunction value)");
        g.has("V", "public V(VNewPlace place)", "public V(VNewPlaceMount place)");
    }

    @Test
    void aCallbackTypeTurnsItsOwnLambdasIntoFunctions() {
        var g = Gen.packages("my-model", "export type Command = (state: string) => boolean;\nexport declare class K { pos(f: () => number | undefined): void; }");
        g.has("Command", "static JSFunction js(Command f) { return Functions.of(f); }");
        g.has("KPosF", "JSNumber call();");
    }

    @Test
    void anyMayBeNothing() { Gen.packages("my-model", "export declare class T { meta(key: string): any; }").has("T", "public JSObject meta(String key) { return Js.call(this, \"meta\", Js.of(key)); }"); }

    @Test
    void aConstantOfAFunctionTypeCanBeCalledAndHandedOn() {
        var g = Gen.packages("my-state", "export type Command = (state: string, dispatch?: (n: number) => void) => boolean;", "my-commands", "import { Command } from 'my-state';\nexport declare const undo: Command;\nexport declare function chain(...commands: readonly Command[]): Command;");
        g.has("MyCommands", "import my_state.CommandDispatch;", "boolean undo(String state, CommandDispatch dispatch)", "Command undo();", "Command chain(Command... commands) { return ", "Js.each(commands, f -> Functions.of(f))");
        g.has("Functions", "return Is.function(f) ? Js.orNull(f) : filled(f);");
    }
}
