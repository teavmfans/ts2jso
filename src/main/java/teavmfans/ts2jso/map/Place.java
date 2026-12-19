package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.model.JType;

/** Where a type stands: the package and name path its nameless parts are called after, the type variables in reach, the type of {@code this}. */
record Place(String pkg, String path, Map<String, String> vars, JType self) {
    Place at(String more) { return new Place(pkg, path + Names.cap(more), vars, self); }
    Place named(String pkg, String path) { return new Place(pkg, path, vars, self); }

    Place with(Map<String, String> more) {
        var all = new LinkedHashMap<>(vars);
        all.putAll(more);
        return new Place(pkg, path, all, self);
    }
}
