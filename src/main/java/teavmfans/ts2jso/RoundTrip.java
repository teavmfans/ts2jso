package teavmfans.ts2jso;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.parse.DtsParser;
import teavmfans.ts2jso.print.TypePrinter;

final class RoundTrip {
    long checked, failed;
    final List<String> mismatches = new ArrayList<>();

    void decls(List<TsDecl> list) {
        for (var d : list) switch (d) {
            case DInterface i -> { i.heritage().forEach(this::check); i.members().forEach(this::member); }
            case DClass k -> { check(k.superClass()); k.implementsTypes().forEach(this::check); k.members().forEach(this::member); }
            case DTypeAlias a -> check(a.type());
            case DFunction f -> check(f.sig());
            case DVar v -> check(v.type());
            case DNamespace n -> decls(n.body());
            case DGlobal g -> decls(g.body());
            case DModule m when m.body() != null -> decls(m.body());
            default -> {}
        }
    }

    void member(TsMember m) {
        switch (m) {
            case MProperty p -> check(p.type());
            case MMethod me -> check(me.sig());
            case MCall c -> check(c.sig());
            case MConstruct c -> check(c.sig());
            case MIndex i -> check(i.type());
            case MGetter g -> check(g.type());
            case MSetter s -> { if (s.param() != null) check(s.param().type()); }
            case MConstructor c -> c.params().forEach(p -> check(p.type()));
        }
    }

    void check(TsType t) {
        if (t == null) return;
        checked++;
        var first = TypePrinter.print(t);
        var reparsed = DtsParser.parseType(first);
        var second = reparsed == null ? "<parse error>" : TypePrinter.print(reparsed);
        if (first.equals(second)) return;
        failed++;
        if (mismatches.size() < 50) mismatches.add(first + "\n    became " + second);
    }
}
