package teavmfans.ts2jso.print;

import module java.base;
import teavmfans.ts2jso.model.*;

/** Turns full class names into simple ones, importing each unless another class already has the simple name. */
final class Imports {
    final String pkg;
    final Map<String, String> bySimple = new TreeMap<>();

    Imports(JDecl d) {
        pkg = d.pkg();
        bySimple.put(d.name(), d.fullName());
        d.typeVars().forEach(v -> bySimple.put(v, v));
        d.methods().forEach(m -> m.typeVars().forEach(v -> bySimple.put(v, v)));
        d.cases().forEach(c -> bySimple.put(c.name(), d.fullName() + "." + c.name()));
    }

    String use(String full) {
        var dot = full.lastIndexOf('.');
        if (dot < 0) return full;
        var simple = full.substring(dot + 1);
        return bySimple.merge(simple, full, (old, _) -> old).equals(full) ? simple : full;
    }

    String use(JType t) {
        if (t.isAnyOf()) return t.name() + " " + use(t.args().getFirst());
        return use(t.name()) + (t.args().isEmpty() ? "" : t.args().stream().map(this::use).collect(Collectors.joining(", ", "<", ">")));
    }

    /** Replaces each {full.Name} in a body. */
    String body(String text) { return Pattern.compile("\\{([a-zA-Z_$][\\w$]*(?:\\.[\\w$]+)+)}").matcher(text).replaceAll(m -> Matcher.quoteReplacement(use(m.group(1)))); }

    String lines() {
        return bySimple.values().stream().filter(n -> n.contains(".")).filter(n -> {
            var p = n.substring(0, n.lastIndexOf('.'));
            return !p.equals(pkg) && !p.equals("java.lang") && Character.isLowerCase(p.charAt(p.lastIndexOf('.') + 1));
        }).sorted().map(n -> "import " + n + ";\n").collect(Collectors.joining());
    }
}
