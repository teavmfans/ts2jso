package teavmfans.ts2jso.patch;

import module java.base;
import teavmfans.ts2jso.ast.*;

/** Puts the declarations of patch/overrides.d.ts in the place of the library's own ones with the same names. */
public final class Overrides {
    private Overrides() {}

    /** @param missing receives the names that replace nothing */
    public static List<TsDecl> apply(List<TsDecl> own, List<TsDecl> overrides, List<String> missing) {
        var replaced = overrides.stream().filter(d -> !isContainer(d)).map(Overrides::name).collect(Collectors.toSet());
        var present = own.stream().map(Overrides::name).collect(Collectors.toSet());
        replaced.stream().filter(n -> !present.contains(n)).sorted().forEach(missing::add);
        var out = new ArrayList<TsDecl>();
        for (var d : own) {
            var inner = overrides.stream().filter(o -> isContainer(o) && o.getClass() == d.getClass() && name(o).equals(name(d))).findFirst().orElse(null);
            if (inner != null) out.add(with(d, apply(body(d), body(inner), missing)));
            else if (!replaced.contains(name(d)) || d instanceof DNamespace) out.add(d);
        }
        overrides.stream().filter(d -> !isContainer(d)).forEach(out::add);
        return out;
    }

    static boolean isContainer(TsDecl d) { return d instanceof DNamespace || d instanceof DModule; }
    static List<TsDecl> body(TsDecl d) { return d instanceof DNamespace n ? n.body() : ((DModule) d).body(); }

    static TsDecl with(TsDecl d, List<TsDecl> body) {
        return switch (d) {
            case DNamespace n -> new DNamespace(n.doc(), n.mods(), n.line(), n.name(), body);
            case DModule m -> new DModule(m.doc(), m.mods(), m.line(), m.name(), body);
            default -> d;
        };
    }

    static String name(TsDecl d) {
        return switch (d) {
            case DInterface x -> x.name();
            case DClass x -> x.name();
            case DTypeAlias x -> x.name();
            case DFunction x -> x.name();
            case DVar x -> x.name();
            case DEnum x -> x.name();
            case DNamespace x -> x.name();
            case DModule x -> x.name();
            default -> "";
        };
    }
}
