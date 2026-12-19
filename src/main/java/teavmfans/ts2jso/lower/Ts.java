package teavmfans.ts2jso.lower;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.print.*;

/** Small constructors and tests for syntax nodes. */
public final class Ts {
    private Ts() {}

    public static final TKeyword
        ANY = new TKeyword("any"),
        NEVER = new TKeyword("never"),
        STRING = new TKeyword("string"),
        NUMBER = new TKeyword("number"),
        BOOLEAN = new TKeyword("boolean"),
        VOID = new TKeyword("void"),
        SYMBOL = new TKeyword("symbol");

    static final Set<String> TOP = Set.of("any", "unknown", "object");

    public static boolean is(TsType t, String... keywords) { return t instanceof TKeyword k && List.of(keywords).contains(k.name()); }
    public static boolean isTop(TsType t) { return t instanceof TKeyword k && TOP.contains(k.name()) || t instanceof TObject o && o.members().isEmpty(); }
    public static boolean isString(TsType t) { return is(t, "string") || t instanceof TLiteral l && l.kind() == LitKind.STRING; }
    public static boolean isNumber(TsType t) { return is(t, "number") || t instanceof TLiteral l && l.kind() == LitKind.NUMBER; }
    public static boolean isBoolean(TsType t) { return is(t, "boolean") || t instanceof TLiteral l && l.kind() == LitKind.BOOLEAN; }
    public static boolean isBigint(TsType t) { return is(t, "bigint") || t instanceof TLiteral l && l.kind() == LitKind.BIGINT; }
    public static boolean isPrimitive(TsType t) { return isString(t) || isNumber(t) || isBoolean(t) || isBigint(t) || is(t, "symbol"); }
    public static boolean isRef(TsType t, String name) { return t instanceof TRef r && r.name().equals(name); }
    public static boolean isLiteral(TsType t, LitKind kind) { return t instanceof TLiteral l && l.kind() == kind; }

    public static TRef ref(String name, TsType... args) { return new TRef(name, List.of(args)); }
    public static TsType arg(TRef r, int i) { return i < r.args().size() ? r.args().get(i) : ANY; }
    /** A type as its declaration writes it: without the marks and package names the generator puts on names. */
    public static String text(TsType t) {
        var s = TypePrinter.print(t);
        return (s.indexOf('#') < 0 ? s : TypePrinter.print(plain(t))).replace("%", "");
    }

    public static String text(TsMember m) { return MemberPrinter.print(AstMap.member(m, Ts::plain)).replace("%", ""); }

    /** The same for the same type only: two packages may each have a Node. */
    public static String key(TsType t) { return TypePrinter.print(t); }

    static TsType plain(TsType t) {
        return switch (AstMap.children(t, Ts::plain)) {
            case TRef r -> new TRef(plain(r.name()), r.args());
            case TQuery q -> new TQuery(plain(q.name()), q.args());
            case null -> null;
            case TsType other -> other;
        };
    }

    public static String plain(String id) { return id.substring(id.indexOf('#') + 1); }
    public static TsType union(List<TsType> ts) { return ts.isEmpty() ? NEVER : ts.size() == 1 ? ts.getFirst() : new TUnion(ts); }

    /** The string, number or name a member is declared under; null for calls, constructors and index signatures. */
    public static String nameOf(TsMember m) {
        return switch (m) {
            case MProperty p -> p.name();
            case MMethod x -> x.name();
            case MGetter g -> g.name();
            case MSetter s -> s.name();
            default -> null;
        };
    }

    public static boolean isOptional(TsMember m) { return m instanceof MProperty p && p.optional() || m instanceof MMethod x && x.optional(); }
}
