package teavmfans.ts2jso.parse;

import module java.base;
import org.junit.jupiter.api.Test;
import teavmfans.ts2jso.ast.*;

import static org.junit.jupiter.api.Assertions.*;
import static teavmfans.ts2jso.print.TypePrinter.print;

class TypeParseTest {
    static TsType t(String s) {
        var t = DtsParser.parseType(s);
        assertNotNull(t, "did not parse: " + s);
        return t;
    }

    @Test
    void conditionalWithInferInFunction() {
        var c = assertInstanceOf(TConditional.class, t("T extends (...args: infer P) => any ? P : never"));
        var f = assertInstanceOf(TFunction.class, c.extendsType());
        assertTrue(f.params().getFirst().rest());
        assertEquals(new TInfer("P", null), f.params().getFirst().type());
        assertEquals(new TRef("P", List.of()), c.then());
    }

    @Test
    void inferConstraintStaysInsideExtendsClause() {
        var c = assertInstanceOf(TConditional.class, t("T extends infer U extends string ? 1 : 2"));
        assertEquals(new TInfer("U", new TKeyword("string")), c.extendsType());
        assertEquals("1", ((TLiteral) c.then()).value());
    }

    @Test
    void inferConstraintInsideTuple() {
        var c = assertInstanceOf(TConditional.class, t("T extends [infer H extends string, ...infer R] ? H : never"));
        var tuple = assertInstanceOf(TTuple.class, c.extendsType());
        assertEquals(new TInfer("H", new TKeyword("string")), tuple.elements().getFirst().type());
        assertTrue(tuple.elements().get(1).rest());
    }

    @Test
    void nestedConditionalInFalseBranch() {
        var c = assertInstanceOf(TConditional.class, t("T extends string ? 1 : T extends number ? 2 : 3"));
        assertInstanceOf(TConditional.class, c.otherwise());
    }

    @Test
    void mappedTypeWithModifiersAndAs() {
        var m = assertInstanceOf(TMapped.class, t("{ -readonly [K in keyof T as `get${K & string}`]-?: T[K] }"));
        assertEquals("-readonly", m.readonlyMod());
        assertEquals("-?", m.optionalMod());
        assertEquals("K", m.key());
        assertInstanceOf(TTemplate.class, m.as());
        assertEquals(new TIndexed(new TRef("T", List.of()), new TRef("K", List.of())), m.value());
    }

    @Test
    void templateLiteral() {
        var tt = assertInstanceOf(TTemplate.class, t("`a-${string}-${number}`"));
        assertEquals(List.of("a-", "-", ""), tt.texts());
        assertEquals(List.of(new TKeyword("string"), new TKeyword("number")), tt.types());
    }

    @Test
    void operatorPrecedence() {
        assertEquals(new TOperator("keyof", new TArray(new TRef("T", List.of()))), t("keyof T[]"));
        assertEquals(new TOperator("readonly", new TArray(new TKeyword("string"))), t("readonly string[]"));
        assertEquals(new TArray(new TOperator("keyof", new TRef("T", List.of()))), t("(keyof T)[]"));
        assertEquals(new TOperator("unique", new TKeyword("symbol")), t("unique symbol"));
    }

    @Test
    void unionsWithLeadingBarAndFunctions() {
        var u = assertInstanceOf(TUnion.class, t("| (() => void) | string"));
        assertInstanceOf(TFunction.class, u.types().getFirst());
        var f = assertInstanceOf(TFunction.class, t("() => void | string"));
        assertInstanceOf(TUnion.class, f.returns());
    }

    @Test
    void typeParamModifiersAndDefaults() {
        var f = assertInstanceOf(TFunction.class, t("<const T extends readonly unknown[], in out U = never>(x: T) => U"));
        assertEquals(EnumSet.of(Modifier.CONST), f.typeParams().getFirst().mods());
        assertEquals(EnumSet.of(Modifier.IN, Modifier.OUT), f.typeParams().get(1).mods());
        assertEquals(new TKeyword("never"), f.typeParams().get(1).defaultType());
    }

    @Test
    void constructorTypesAndPredicates() {
        var f = assertInstanceOf(TFunction.class, t("abstract new (...a: any[]) => object"));
        assertTrue(f.construct() && f.isAbstract());
        assertEquals(new TPredicate("x", new TRef("Foo", List.of()), false), ((TFunction) t("(x: unknown) => x is Foo")).returns());
        assertEquals(new TPredicate("this", new TRef("T", List.of()), true), ((TFunction) t("() => asserts this is T")).returns());
        assertEquals(new TPredicate("v", null, true), ((TFunction) t("(v: unknown) => asserts v")).returns());
    }

    @Test
    void queriesImportsAndLiterals() {
        assertEquals(new TQuery("globalThis.crypto", List.of()), t("typeof globalThis.crypto"));
        assertEquals(new TImportType(false, "./x", "A.B", List.of(new TKeyword("string"))), t("import(\"./x\").A.B<string>"));
        assertEquals(new TLiteral(LitKind.NUMBER, "-1"), t("-1"));
        assertEquals(new TLiteral(LitKind.BIGINT, "10"), t("10n"));
        assertEquals("[name: string, age?: number, ...rest: boolean[]]", print(t("[name: string, age?: number, ...rest: boolean[]]")));
    }
}
