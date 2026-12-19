package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.model.*;

/** What a Java type already has from its parents, and what Java and TeaVM allow to be declared again. */
final class Inheritance {
    final Decls decls;
    final JDecl d;

    record From(JDecl owner, JMethod method) {}

    Inheritance(Decls decls, JDecl d) {
        this.decls = decls;
        this.d = d;
    }

    static Stream<JType> parents(JDecl d) { return Stream.concat(Stream.ofNullable(d.superClass()), d.interfaces().stream()); }

    /** Inherited methods by key, the parent class's first, type arguments filled in. */
    Map<String, From> all() {
        var out = new LinkedHashMap<String, From>();
        collect(d, Map.of(), out);
        return out;
    }

    void collect(JDecl of, Map<String, JType> with, Map<String, From> out) {
        parents(of).forEach(t -> {
            var up = decls.get(t);
            if (up == null) return;
            var args = new HashMap<String, JType>();
            for (var i = 0; i < up.typeVars().size() && i < t.args().size(); i++) args.put(up.typeVars().get(i), fill(t.args().get(i), with));
            up.methods().stream().filter(m -> m.kind() != MethodKind.CONSTRUCTOR && !m.isPrivate()).forEach(m -> out.putIfAbsent(m.key(), new From(up, fill(m, args))));
            collect(up, args, out);
        });
    }

    Map<String, JMethod> allWithOwn() {
        var out = new LinkedHashMap<String, JMethod>();
        d.methods().stream().filter(m -> !m.isStatic()).forEach(m -> out.put(m.key(), m));
        all().forEach((k, f) -> { if (!f.method.isStatic()) out.putIfAbsent(k, f.method); });
        return out;
    }

    static JType fill(JType t, Map<String, JType> with) {
        if (with.isEmpty()) return t;
        if (t.isVariable() && with.containsKey(t.name())) return with.get(t.name());
        return t.args().isEmpty() ? t : JType.of(t.name(), t.args().stream().map(a -> fill(a, with)).toList());
    }

    static JMethod fill(JMethod m, Map<String, JType> with) {
        if (with.isEmpty()) return m;
        var own = new HashMap<>(with);
        m.typeVars().forEach(own::remove);
        return new JMethod().id(m.id()).kind(m.kind()).name(m.name()).jsName(m.jsName()).typeVars(m.typeVars()).returns(fill(m.returns(), own))
                .params(m.params().stream().map(p -> JParam.of(p.name(), fill(p.type(), own))).toList()).varargs(m.varargs()).isStatic(m.isStatic()).body(m.body()).doc(m.doc()).self(m.self());
    }

    boolean isSubtype(JType a, JType b) {
        if (a.equals(b) || a.name().equals(b.name())) return true;
        if (a.isPrimitive() || b.isPrimitive() || a.name().startsWith("java.")) return false;
        if (b.equals(JType.JS)) return true;
        var d = decls.get(a);
        return d != null && parents(d).anyMatch(p -> isSubtype(p, b));
    }

    /** {@code replace(...): this} of a parent class, and the writers of a parent's options object, answer with this type here, so that calls chain. */
    void narrowSelf() {
        var own = d.methods().stream().map(JMethod::key).collect(Collectors.toSet());
        for (var e : all().entrySet()) {
            var m = e.getValue().method;
            var owner = e.getValue().owner;
            if (m.self() && !m.isStatic() && !own.contains(e.getKey()) && (d.data() ? owner.data() : !owner.isInterface())) d.methods().add(fill(m, Map.of("", JType.JS)).returns(d.type()).doc(null));
        }
    }

    /** A class that can be made with new must have every method of its interfaces; TeaVM calls them by name. */
    void implementMissing() {
        var all = all();
        var own = d.methods().stream().map(JMethod::key).collect(Collectors.toSet());
        for (var e : all.entrySet()) {
            var m = e.getValue().method;
            if (!e.getValue().owner.isInterface() || m.kind() == MethodKind.GLUE || m.isStatic() || own.contains(e.getKey())) continue;
            d.methods().add(fill(m, Map.of("", JType.JS)));
        }
    }
}
