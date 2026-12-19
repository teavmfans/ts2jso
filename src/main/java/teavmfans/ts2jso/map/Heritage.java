package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.lower.*;
import teavmfans.ts2jso.model.*;

/** Parents of a Java type. Java allows one parent class; what does not fit is copied in instead of inherited. */
final class Heritage {
    final DeclMap map;
    final Lowering x;
    final Decls decls;
    final JDecl d;
    final Place p;

    Heritage(DeclMap map, JDecl d, Place p) {
        this.map = map;
        this.x = map.x;
        this.decls = map.decls;
        this.d = d;
        this.p = p;
    }

    void apply(Parts parts) {
        d.doc(parts.doc).line(parts.line);
        for (var t : List.copyOf(parts.parents)) parent(x.head(t), parts);
        if (d.kind() != DeclKind.CLASS) return;
        var own = x.program().symbol(d.id());
        var hidden = own != null && !own.scope().hasAtRuntime(own.name());
        if (hidden) x.note("not-exported");
        d.transparent(hidden || decls.rules.noConstructor(d.id()) || !parts.declaredClass && parts.constructors.isEmpty());
        d.isAbstract(parts.isAbstract || d.transparent());
    }

    void parent(TsType t, Parts parts) {
        if (t instanceof TObject o) { parts.instance.addAll(o.members()); return; }
        if (Ts.isTop(t)) return;
        var s = x.symbol(t);
        if (!(t instanceof TRef r) || s == null && LibTypes.get(r.name()) == null) { x.note("parent:" + Ts.text(t)); return; }
        if (s != null && x.kind(s) != Kind.CLASS && x.kind(s) != Kind.INTERFACE) { x.note("parent:" + Ts.text(t)); return; }
        var type = r.name().equals("Array") ? decls.types.reference(new TRef("ReadonlyArray", r.args()), p) : decls.types.reference(r, p);
        if (s != null ? x.kind(s) == Kind.CLASS : LibTypes.isClass(r.name())) {
            if (d.superClass() == null && d.kind() == DeclKind.CLASS) d.superClass(type);
            else if (!type.equals(d.superClass())) { x.note("second-parent-class"); parts.instance.addAll(x.members(r)); }
        } else if (!d.interfaces().contains(type)) d.interfaces().add(type);
    }

    void fillParents() {
        parents().forEach(decls::fill);
    }

    List<JDecl> parents() {
        var out = new ArrayList<JDecl>();
        if (decls.get(d.superClass()) != null) out.add(decls.get(d.superClass()));
        d.interfaces().stream().map(decls::get).filter(Objects::nonNull).forEach(out::add);
        return out;
    }

    /** Two parent interfaces that both bring a method with the same parameters cannot both be inherited. */
    void dropClashingParents(Parts parts) {
        if (d.kind() != DeclKind.INTERFACE || d.interfaces().size() < 2) return;
        var kept = new HashMap<String, JMethod>();
        for (var type : List.copyOf(d.interfaces())) {
            var parent = decls.get(type);
            if (parent == null) continue;
            var methods = new Inheritance(decls, parent).allWithOwn();
            var clash = methods.entrySet().stream().anyMatch(e -> {
                var other = kept.get(e.getKey());
                return other != null && other != e.getValue() && (other.kind() == MethodKind.GLUE || e.getValue().kind() == MethodKind.GLUE || !other.returns().equals(e.getValue().returns()));
            });
            if (!clash) { methods.forEach(kept::putIfAbsent); continue; }
            d.interfaces().remove(type);
            x.note("parent-copied");
            parts.parents.stream().map(x::head).filter(t -> x.symbol(t) != null && decls.bySymbol.get(x.symbol(t).id()) == parent).forEach(t -> parts.instance.addAll(x.members(t)));
        }
    }

    /** An object of properties only (or of optional handlers only) is one the caller makes, so it gets create() and chaining writers. */
    boolean isData(Parts parts) {
        if (d.kind() != DeclKind.INTERFACE || !d.interfaces().stream().allMatch(i -> decls.get(i) == null ? i.name().endsWith(".JSRecord") : decls.get(i).data())) return false;
        var own = parts.instance.stream().filter(m -> !(m instanceof MIndex)).toList();
        if (own.isEmpty()) return !d.interfaces().isEmpty() && decls.get(d.interfaces().getFirst()) != null;
        var properties = own.stream().allMatch(MProperty.class::isInstance);
        var optional = own.stream().allMatch(Ts::isOptional);
        var readOnly = own.stream().allMatch(m -> Parts.mods(m).contains(Modifier.READONLY));
        return (properties || optional) && (!readOnly || !d.interfaces().isEmpty());
    }
}
