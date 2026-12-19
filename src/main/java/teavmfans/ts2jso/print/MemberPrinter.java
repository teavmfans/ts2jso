package teavmfans.ts2jso.print;

import module java.base;
import teavmfans.ts2jso.ast.*;

import static java.util.stream.Collectors.joining;
import static teavmfans.ts2jso.print.TypePrinter.*;

public final class MemberPrinter {
    private MemberPrinter() {}

    public static String object(List<TsMember> members) {
        return members.isEmpty() ? "{}" : "{ " + members.stream().map(MemberPrinter::print).collect(joining("; ")) + " }";
    }

    public static String print(TsMember m) {
        return switch (m) {
            case MProperty p -> mods(p.mods()) + name(p.name(), p.nameKind()) + (p.optional() ? "?" : "") + (p.type() == null ? "" : ": " + TypePrinter.print(p.type()));
            case MMethod me -> mods(me.mods()) + name(me.name(), me.nameKind()) + (me.optional() ? "?" : "") + sig(me.sig());
            case MCall c -> sig(c.sig());
            case MConstruct c -> "new " + sig(c.sig());
            case MIndex i -> mods(i.mods()) + "[" + params(i.params()).substring(1, params(i.params()).length() - 1) + "]: " + TypePrinter.print(i.type());
            case MGetter g -> mods(g.mods()) + "get " + name(g.name(), g.nameKind()) + "()" + (g.type() == null ? "" : ": " + TypePrinter.print(g.type()));
            case MSetter s -> mods(s.mods()) + "set " + name(s.name(), s.nameKind()) + "(" + (s.param() == null ? "" : param(s.param())) + ")";
            case MConstructor c -> mods(c.mods()) + "constructor" + params(c.params());
        };
    }

    public static String sig(TFunction f) {
        return typeParams(f.typeParams()) + params(f.params()) + (f.returns() == null ? "" : ": " + TypePrinter.print(f.returns()));
    }

    static String name(String name, NameKind kind) {
        return switch (kind) {
            case STRING -> quote(name);
            case COMPUTED -> "[" + name + "]";
            default -> name;
        };
    }
}
