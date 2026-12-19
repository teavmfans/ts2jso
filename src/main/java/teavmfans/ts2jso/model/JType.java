package teavmfans.ts2jso.model;

import module java.base;
import datapotter.datahelper.Data;

/** A Java type by full class name; a name without a dot is a primitive or a type variable. */
@Data
public final class JType extends JType_A {
    String name;
    List<JType> args = List.of();

    public static final JType
        VOID = of("void"), DOUBLE = of("double"), INT = of("int"), BOOLEAN = of("boolean"),
        STRING = of("java.lang.String"), BOXED_DOUBLE = of("java.lang.Double"), BOXED_INT = of("java.lang.Integer"), BOXED_BOOLEAN = of("java.lang.Boolean"),
        JS = of("org.teavm.jso.JSObject"), JS_STRING = of("org.teavm.jso.core.JSString"), JS_NUMBER = of("org.teavm.jso.core.JSNumber"),
        JS_BOOLEAN = of("org.teavm.jso.core.JSBoolean"), JS_BIGINT = of("org.teavm.jso.core.JSBigInt"), JS_UNDEFINED = of("org.teavm.jso.core.JSUndefined"),
        JS_FUNCTION = of("org.teavm.jso.core.JSFunction"), ANY_ARG = of("?"), JS_SYMBOL = of("org.teavm.jso.core.JSSymbol", of("?"));

    public static JType of(String name, JType... args) { return of(name, List.of(args)); }

    public static JType of(String name, List<JType> args) {
        var t = new JType();
        t.name = name;
        t.args = args;
        return t;
    }

    /** {@code ? extends T} as a type argument. */
    public static JType anyOf(JType t) { return of("? extends", t); }
    public boolean isAnyOf() { return name.equals("? extends"); }

    public boolean isPrimitive() { return this.equals(DOUBLE) || this.equals(INT) || this.equals(BOOLEAN) || this.equals(VOID); }
    public boolean isVariable() { return name.indexOf('.') < 0 && !isPrimitive() && !name.startsWith("?"); }
    public String erased() { return isVariable() ? JS.name : name; }
    public String simple() { return name.substring(name.lastIndexOf('.') + 1); }

    /** The type with imports left out, for names, reports and api.txt. */
    public String shortText() { return isAnyOf() ? "? extends " + args.getFirst().shortText() : simple() + (args.isEmpty() ? "" : args.stream().map(JType::shortText).collect(Collectors.joining(", ", "<", ">"))); }
}
