package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.model.*;
import teavmfans.ts2jso.print.TypePrinter;

/** Builds methods: native ones where TeaVM converts everything itself, otherwise a Java body over the runtime helpers. */
final class Glue {
    static final String JS = Read.JS;
    final Decls decls;
    /** The Java package of the library the methods are for. */
    final String root;

    /** Where the target lives: an object, the class itself, or the global scope or module. */
    enum Target { OBJECT, CLASS, TOP }

    Glue(Decls decls, String root) {
        this.decls = decls;
        this.root = root;
    }

    boolean isDirect(List<Arg> args, Read read) {
        return read.glue() == null && args.stream().allMatch(a -> a.constant() == null && !isUnion(a.type()) && !decls.fillsMissing(a.type()) && !(a.rest() && decls.isFunctor(a.type())));
    }

    boolean isUnion(JType t) { var d = decls.get(t); return d != null && d.kind() == DeclKind.UNION; }

    String value(String name, JType t) {
        if (!decls.isFunctor(t)) return JS + ".of(" + name + ")";
        decls.converted(t, root);
        return "{" + root + ".Functions}.of(" + name + ")";
    }

    static JMethod shape(List<Arg> args, Read read, Target target) {
        return new JMethod().returns(read.type()).params(args.stream().filter(a -> a.constant() == null).map(a -> JParam.of(a.name(), a.type())).toList())
                .varargs(!args.isEmpty() && args.getLast().rest()).isStatic(target != Target.OBJECT);
    }

    /** The methods for one overload: itself, and before it the private native it stands on when the target is not an object. */
    List<JMethod> call(String jsName, String name, List<Arg> args, Read read, Target target) {
        var m = shape(args, read, target).name(name).jsName(jsName);
        if (isDirect(args, read)) return List.of(m.kind(MethodKind.CALL).topLevel(target == Target.TOP));
        var values = new ArrayList<String>();
        for (var a : args) values.add(a.constant() != null ? JS + ".of(" + TypePrinter.quote(a.constant()) + ")" : a.rest() ? rest(a) : value(a.name(), a.type()));
        m.kind(MethodKind.GLUE);
        if (target == Target.OBJECT) {
            var rest = m.varargs() ? values.removeLast() : null;
            var list = values.isEmpty() ? "" : ", " + String.join(", ", values);
            var call = rest == null ? JS + ".call(this, " + TypePrinter.quote(jsName) + list + ")" : JS + ".callRest(this, " + TypePrinter.quote(jsName) + ", " + rest + list + ")";
            return List.of(m.body(result(read, call, false)));
        }
        var raw = new JMethod().kind(MethodKind.CALL).name(Names.identifier(jsName) + "$").jsName(jsName).isStatic(true).isPrivate(true).topLevel(target == Target.TOP).returns(JType.JS)
                .params(args.stream().map(a -> JParam.of(a.name(), JType.JS)).toList()).varargs(m.varargs());
        return List.of(raw, m.body(result(read, raw.name() + "(" + String.join(", ", values) + ")", true)));
    }

    String rest(Arg a) {
        if (decls.isFunctor(a.type())) { decls.converted(a.type(), root); return JS + ".each(" + a.name() + ", f -> {" + root + ".Functions}.of(f))"; }
        return a.type().equals(JType.JS) ? a.name() : JS + ".all(" + a.name() + ")";
    }

    static String result(Read read, String call, boolean mayBeUndefined) {
        if (read.type().equals(JType.VOID)) return call + ";";
        var convert = read.fromRaw();
        return "return " + convert.formatted(mayBeUndefined && convert.equals("%s") ? JS + ".orNull(" + call + ")" : call) + ";";
    }

    List<JMethod> reader(String jsName, String name, Read read, Target target) {
        var m = shape(List.of(), read, target).name(name).jsName(jsName);
        if (read.glue() == null) return List.of(m.kind(MethodKind.GET).topLevel(target == Target.TOP));
        m.kind(MethodKind.GLUE);
        if (target == Target.OBJECT) return List.of(m.body(result(read, JS + ".get(this, " + TypePrinter.quote(jsName) + ")", false)));
        var raw = new JMethod().kind(MethodKind.GET).name(Names.identifier(jsName) + "$").jsName(jsName).isStatic(true).isPrivate(true).topLevel(target == Target.TOP).returns(JType.JS);
        return List.of(raw, m.body(result(read, raw.name() + "()", true)));
    }

    /** A writer; with {@code self} it returns the object, so that writers chain. */
    JMethod writer(String jsName, String name, JType type, JType self) {
        var m = new JMethod().name(name).jsName(jsName).params(List.of(JParam.of("value", type)));
        if (self == null && !isUnion(type) && !decls.fillsMissing(type)) return m.kind(MethodKind.SET);
        var set = JS + ".set(this, " + TypePrinter.quote(jsName) + ", " + value("value", type) + ");";
        return m.kind(MethodKind.GLUE).self(self != null).returns(self == null ? JType.VOID : self).body(self == null ? set : set + " return this;");
    }
}
