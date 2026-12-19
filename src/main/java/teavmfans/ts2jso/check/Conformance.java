package teavmfans.ts2jso.check;

import module java.base;
import teavmfans.ts2jso.binding.*;
import teavmfans.ts2jso.model.*;

/** The questions to the real runtime: does every class, function and variable the binding names exist there? Made from the Java types, so nobody writes them. */
final class Conformance {
    private Conformance() {}

    static String questions(Generation g) {
        var out = new ArrayList<Map<String, Object>>();
        for (var d : g.decls()) {
            var id = g.ids().shown(d.id());
            if (d.kind() == DeclKind.CLASS && !d.transparent()) {
                var members = new TreeMap<String, String>();
                var statics = new TreeMap<String, String>();
                d.methods().stream().filter(m -> m.kind() != MethodKind.CONSTRUCTOR && m.jsName() != null && !m.jsName().equals("toString")).forEach(m -> {
                    if (m.isStatic()) statics.put(m.jsName(), id + "::" + m.jsName());
                    else if (m.certain()) members.put(m.jsName(), id + "." + m.jsName());
                });
                out.add(question(id, "class", d.module(), d.jsName().split("\\."), members, statics));
            } else if (d.kind() == DeclKind.STATICS && !d.name().equals("Functions")) {
                var names = new TreeMap<String, String>();
                d.methods().stream().filter(m -> m.jsName() != null).forEach(m -> names.put(m.jsName(), id + (d.jsName() == null ? "." : "::") + m.jsName()));
                out.add(question(id, "scope", d.module(), d.jsName() == null ? new String[0] : d.jsName().split("\\."), Map.of(), names));
            }
        }
        return Json.line(out);
    }

    static Map<String, Object> question(String id, String kind, String module, String[] path, Map<String, String> members, Map<String, String> statics) {
        var q = new LinkedHashMap<String, Object>();
        q.put("id", id);
        q.put("kind", kind);
        q.put("module", module);
        q.put("path", path);
        q.put("members", members);
        q.put("statics", statics);
        return q;
    }
}
