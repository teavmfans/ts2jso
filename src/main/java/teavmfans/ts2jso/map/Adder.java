package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.lower.Lowering;
import teavmfans.ts2jso.model.*;

/** Adds methods to a type, keeping to the rules of Java and of TeaVM: no repeated signature, no helper-backed method over an inherited one. */
final class Adder {
    final Lowering x;
    final JDecl d;
    final Inheritance up;
    final Map<String, Inheritance.From> inherited;
    final Map<String, JMethod> own = new HashMap<>();

    Adder(Lowering x, Decls decls, JDecl d) {
        this.x = x;
        this.d = d;
        this.up = new Inheritance(decls, d);
        this.inherited = up.all();
    }

    /** Returns the signature as added, or null when the type has it already. */
    String add(JMethod m) {
        if (m.key().equals("toString()") && m.returns().equals(JType.STRING)) return m.apiText(d.name());
        if (m.kind() == MethodKind.CONSTRUCTOR) return own.putIfAbsent("new" + m.key(), m) == null ? put(m) : null;
        if (d.data() && m.key().equals("create()")) return rename(m);
        var same = own.get(m.key());
        if (same != null) {
            if (!same.isStatic().equals(m.isStatic())) return rename(m);
            if (!same.returns().equals(m.returns()) && !m.isPrivate()) x.note("overload-merged");
            return null;
        }
        var from = inherited.get(m.key());
        if (from == null) return put(m);
        var old = from.method();
        if (!old.isStatic().equals(m.isStatic())) return rename(m);
        if (old.returns().erased().equals(m.returns().erased())) {
            if (d.isInterface() || !from.owner().isInterface() || old.kind() == MethodKind.GLUE) return m.apiText(from.owner().name());
            return put(old.params().equals(m.params()) && m.kind() != MethodKind.GLUE ? m : old);
        }
        if (boxed(m.returns()).equals(old.returns())) return m.apiText(from.owner().name());
        return up.isSubtype(m.returns(), old.returns()) ? put(m) : rename(m);
    }

    static JType boxed(JType t) { return t.equals(JType.INT) ? JType.BOXED_INT : t.equals(JType.DOUBLE) ? JType.BOXED_DOUBLE : t.equals(JType.BOOLEAN) ? JType.BOXED_BOOLEAN : t; }

    String rename(JMethod m) {
        x.note("renamed");
        return add(m.name(m.name() + "_"));
    }

    String put(JMethod m) {
        own.putIfAbsent(m.key(), m);
        d.methods().add(m);
        return m.apiText(d.name());
    }
}
