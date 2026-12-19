package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.lower.*;

/** The property whose literal type differs in every object member of a union ({@code kind: "circle" | "square"}), found in the declarations. */
final class Tags {
    final String property;
    final Map<TsType, List<TLiteral>> literals = new IdentityHashMap<>();
    final Set<TsType> optional = Collections.newSetFromMap(new IdentityHashMap<>());

    Tags(String property) { this.property = property; }

    static Tags of(Lowering x, List<TsType> types, String rule) {
        var objects = types.stream().filter(t -> t instanceof TObject || t instanceof TIntersection || x.kind(t) == Kind.INTERFACE).toList();
        if (objects.size() < 2) return null;
        var names = rule != null ? List.of(rule) : x.members(objects.getFirst()).stream().map(Ts::nameOf).filter(Objects::nonNull).distinct().toList();
        for (var name : names) {
            var tags = tryName(x, objects, name);
            if (tags != null) return tags;
        }
        return null;
    }

    static Tags tryName(Lowering x, List<TsType> objects, String name) {
        var out = new Tags(name);
        var seen = new HashSet<String>();
        for (var o : objects) {
            var m = x.members(o).stream().filter(p -> p instanceof MProperty && name.equals(Ts.nameOf(p))).map(MProperty.class::cast).findFirst().orElse(null);
            if (m == null) return null;
            var n = x.norm(m.type());
            if (n.types().isEmpty() || !n.types().stream().allMatch(t -> t instanceof TLiteral l && l.kind() != LitKind.BIGINT)) return null;
            for (var t : n.types()) if (!seen.add(Ts.text(t))) return null;
            out.literals.put(o, n.types().stream().map(TLiteral.class::cast).toList());
            if (m.optional() || n.missing()) out.optional.add(o);
        }
        return out.optional.size() > 1 ? null : out;
    }

    String label(TsType t) {
        var ls = literals.get(t);
        return ls == null ? null : ls.stream().map(l -> l.kind() == LitKind.STRING ? Names.cap(l.value()) : Names.cap(property) + Names.cap(l.value())).collect(Collectors.joining("Or"));
    }

    /** Null for the member whose tag may be absent: it is the one left over. */
    String test(TsType t) {
        if (!literals.containsKey(t) || optional.contains(t)) return null;
        return literals.get(t).stream().map(l -> Unions.IS + ".tagged(js, " + teavmfans.ts2jso.print.TypePrinter.quote(property) + ", "
                + (l.kind() == LitKind.STRING ? teavmfans.ts2jso.print.TypePrinter.quote(l.value()) : l.value()) + ")").collect(Collectors.joining(" || "));
    }
}
