package teavmfans.ts2jso.parse;

import module java.base;
import org.junit.jupiter.api.Test;
import teavmfans.ts2jso.ast.*;

import static org.junit.jupiter.api.Assertions.*;

class DeclParseTest {
    static ParseResult p(String src) { return DtsParser.parse("<test>", src); }

    @Test
    void lineBreakEndsTypeBeforeIndexSignature() {
        var r = p("interface A {\n  foo: string\n  [key: string]: any\n  bar: Map\n  <T>(x: T): T\n}");
        assertEquals(List.of(), r.diagnostics());
        var members = ((DInterface) r.decls().getFirst()).members();
        assertEquals(4, members.size());
        assertInstanceOf(MIndex.class, members.get(1));
        assertInstanceOf(MCall.class, members.get(3));
    }

    @Test
    void interfacePlusVarIsTheBrowserClassPattern() {
        var r = p("interface Response { readonly ok: boolean; json<T>(): Promise<T>; }\ndeclare var Response: { prototype: Response; new (body?: string): Response; error(): Response; };");
        assertEquals(List.of(), r.diagnostics());
        var v = assertInstanceOf(DVar.class, r.decls().get(1));
        var members = assertInstanceOf(TObject.class, v.type()).members();
        assertInstanceOf(MConstruct.class, members.get(1));
        assertEquals(EnumSet.of(Modifier.DECLARE), v.mods());
    }

    @Test
    void classMembers() {
        var r = p("export declare abstract class DurableObject<Env = unknown> implements Rpc.DurableObjectBranded {\n"
                + "  constructor(ctx: DurableObjectState, env: Env);\n  static readonly x = 1;\n  protected ctx: DurableObjectState;\n"
                + "  get size(): number;\n  set size(v: number);\n  [Symbol.iterator](): Iterator<string>;\n  webSocketMessage?(ws: WebSocket, message: string | ArrayBuffer): void | Promise<void>;\n}");
        assertEquals(List.of(), r.diagnostics());
        var k = (DClass) r.decls().getFirst();
        assertEquals(EnumSet.of(Modifier.EXPORT, Modifier.DECLARE, Modifier.ABSTRACT), k.mods());
        var m = k.members();
        assertInstanceOf(MConstructor.class, m.get(0));
        assertEquals(EnumSet.of(Modifier.STATIC, Modifier.READONLY), ((MProperty) m.get(1)).mods());
        assertInstanceOf(MGetter.class, m.get(3));
        assertInstanceOf(MSetter.class, m.get(4));
        assertEquals(NameKind.COMPUTED, ((MMethod) m.get(5)).nameKind());
        assertTrue(((MMethod) m.get(6)).optional());
    }

    @Test
    void modulesNamespacesAndExports() {
        var r = p("declare module \"cloudflare:workers\" {\n  export = CloudflareWorkersModule;\n}\ndeclare module \"assets:*\";\n"
                + "declare namespace A.B { const x: number; }\nexport { a, type b as c } from \"./m\";\nexport * as ns from \"./n\";\n"
                + "import X, { type Y } from \"y\";\nimport Z = require(\"z\");\nexport as namespace Lib;\ndeclare global { interface Window { v: 1 } }\nexport default Foo;");
        assertEquals(List.of(), r.diagnostics());
        var d = r.decls();
        assertInstanceOf(DExportAssign.class, ((DModule) d.get(0)).body().getFirst());
        assertNull(((DModule) d.get(1)).body());
        var inner = (DNamespace) ((DNamespace) d.get(2)).body().getFirst();
        assertEquals("B", inner.name());
        assertTrue(((DExport) d.get(3)).specs().get(1).typeOnly());
        assertEquals("ns", ((DExportStar) d.get(4)).name());
        assertEquals("X", ((DImport) d.get(5)).name());
        assertEquals("z", ((DImportEquals) d.get(6)).module());
        assertInstanceOf(DExportAsNamespace.class, d.get(7));
        assertInstanceOf(DGlobal.class, d.get(8));
        assertTrue(((DExportAssign) d.get(9)).isDefault());
    }

    @Test
    void recoversFromBrokenMembersAndStatements() {
        var r = p("interface A { foo: ; bar: string }\ntype = oops;\ntype B = string;");
        assertEquals(2, r.diagnostics().size(), r.diagnostics().toString());
        var a = (DInterface) r.decls().getFirst();
        assertEquals("bar", ((MProperty) a.members().getLast()).name());
        assertEquals("B", ((DTypeAlias) r.decls().getLast()).name());
    }

    @Test
    void docsAndReferences() {
        var r = p("/// <reference types=\"node\" />\n/** The fetch handler. */\ndeclare function f(x: string): void;");
        assertEquals(List.of("<reference types=\"node\" />"), r.references());
        assertEquals("/** The fetch handler. */", ((DFunction) r.decls().getFirst()).doc());
    }
}
