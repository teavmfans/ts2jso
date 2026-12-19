package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.lower.*;
import teavmfans.ts2jso.model.JType;

/** Writes one TypeScript signature out as Java overloads: one per member of a parameter's union, one per optional parameter left out. */
final class Signatures {
    static final int MOST = 6;
    final TypeMap types;

    Signatures(TypeMap types) { this.types = types; }

    /** @param literalAt the parameter that only names the overload ({@code type: "json"}), or -1 */
    List<List<Arg>> expand(TFunction sig, Place p, boolean constructor, int literalAt) {
        var params = sig.params().stream().filter(a -> !a.name().equals("this")).toList();
        var choices = new ArrayList<List<Arg>>();
        for (var i = 0; i < params.size(); i++) choices.add(choices(params.get(i), i, p, i == literalAt));
        limit(choices, params, p, constructor);
        var required = 0;
        for (var i = 0; i < params.size(); i++) if (!params.get(i).optional() && !params.get(i).rest()) required = i + 1;
        var rest = !params.isEmpty() && params.getLast().rest();
        var out = new ArrayList<List<Arg>>();
        for (var n = required; n <= params.size(); n++) {
            if (rest && n == params.size() - 1) continue;
            out.addAll(combine(choices.subList(0, n)));
        }
        return out;
    }

    List<Arg> choices(Param a, int i, Place p, boolean literal) {
        var name = Names.param(a.name(), i);
        if (literal) return List.of(new Arg(name, JType.STRING, ((TLiteral) types.x.norm(a.type()).first()).value(), false));
        if (!a.rest()) return types.write(a.type(), p.at(name)).stream().map(t -> new Arg(name, t, null, false)).toList();
        var h = types.x.head(a.type());
        var element = h instanceof TArray x ? x.element() : h instanceof TRef r && !r.args().isEmpty() ? r.args().getFirst() : Ts.ANY;
        var one = types.write(element, p.at(name)).stream().map(t -> t.equals(JType.INT) ? JType.DOUBLE : t).toList();
        return List.of(new Arg(name, one.size() == 1 && !types.decls.isFunctor(one.getFirst()) && !one.getFirst().isVariable() ? one.getFirst() : JType.JS, null, true));
    }

    /** Too many combinations: the parameter with most choices takes the union type instead, with the plain string or number kept beside it. */
    void limit(List<List<Arg>> choices, List<Param> params, Place p, boolean constructor) {
        while (choices.stream().mapToInt(List::size).reduce(1, (a, b) -> a * b) > MOST) {
            var at = IntStream.range(0, choices.size()).boxed().max(Comparator.comparingInt(i -> choices.get(i).size())).orElseThrow();
            var old = choices.get(at);
            var name = old.getFirst().name();
            if (constructor) types.x.note("parameter-widened");
            var whole = new Arg(name, constructor ? JType.JS : types.writeWhole(params.get(at).type(), p.at(name)), null, false);
            var less = new ArrayList<>(old.stream().filter(a -> a.type().isPrimitive() || a.type().equals(JType.STRING)).toList());
            less.add(whole);
            choices.set(at, less.size() < old.size() ? less : List.of(whole));
        }
    }

    static List<List<Arg>> combine(List<List<Arg>> choices) {
        var out = List.<List<Arg>>of(List.of());
        for (var c : choices) out = out.stream().flatMap(head -> c.stream().map(a -> Stream.concat(head.stream(), Stream.of(a)).toList())).toList();
        return out;
    }
}
