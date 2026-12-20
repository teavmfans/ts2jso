package teavmfans.ts2jso.map;

import module java.base;
import teavmfans.ts2jso.model.JType;
import teavmfans.ts2jso.scope.Scope;

/** Java names from TypeScript names, always by a fixed rule so that a second run gives the same names. */
public final class Names {
    private Names() {}

    static final Set<String>
        KEYWORDS = Set.of("abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const", "continue", "default", "do", "double", "else", "enum",
            "extends", "false", "final", "finally", "float", "for", "goto", "if", "implements", "import", "instanceof", "int", "interface", "long", "native", "new", "null",
            "package", "private", "protected", "public", "return", "short", "static", "strictfp", "super", "switch", "synchronized", "this", "throw", "throws", "transient",
            "true", "try", "void", "volatile", "while", "_"),
        OBJECT_FINAL = Set.of("wait", "notify", "notifyAll", "getClass", "finalize"),
        LANG = Set.of("Object", "String", "Double", "Boolean", "Integer", "Override", "Deprecated", "SafeVarargs", "Record", "Enum");

    static String identifier(String s) {
        var id = s.replaceAll("[^A-Za-z0-9_$]+", "_");
        if (id.isEmpty()) id = "_";
        if (Character.isDigit(id.charAt(0))) id = "_" + id;
        return KEYWORDS.contains(id) ? id + "_" : id;
    }

    static String method(String s) { var id = identifier(s); return OBJECT_FINAL.contains(id) ? id + "_" : id; }
    static String type(String s) { var id = identifier(s); return LANG.contains(id) ? id + "_" : id; }
    static String param(String s, int index) { return s == null || s.startsWith("{") || s.startsWith("[") ? index == 0 ? "options" : "options" + (index + 1) : identifier(s); }

    /** "list_complete" and "list-complete" become ListComplete. */
    static String cap(String s) {
        return Arrays.stream(s.split("[^A-Za-z0-9]+")).filter(p -> !p.isEmpty()).map(p -> Character.toUpperCase(p.charAt(0)) + p.substring(1)).collect(Collectors.joining());
    }

    /** A class next to the package of the same namespace: javac wants different names for them. */
    static String capital(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }

    static String constant(String value) {
        var id = value.replaceAll("([a-z0-9])([A-Z])", "$1_$2").replaceAll("[^A-Za-z0-9]+", "_").replaceAll("^_+|_+$", "").toUpperCase();
        return id.isEmpty() ? "EMPTY" : Character.isDigit(id.charAt(0)) ? "_" + id : id;
    }

    /** A type variable: the short TypeScript ones as they are, the long ones with a T so that they never hide a class. */
    static String variable(String s) { return s.length() <= 2 || s.startsWith("T") && Character.isUpperCase(s.charAt(1)) ? s : "T" + cap(s); }

    static String pkg(Scope s) {
        if (s.isMain() || s.isGlobal()) return s.root();
        if (s.module() != null && s.jsPath().isEmpty()) return s.root() + "." + part(s.module());
        return pkg(s.outer()) + "." + part(last(s));
    }

    /** The scope's own name at the end of its path. */
    static String last(Scope s) { return s.path().substring(s.path().lastIndexOf('#') + 1).replaceFirst("^.*[./]", ""); }

    static String part(String s) { var id = s.replaceAll("[^A-Za-z0-9]+", "_").replaceAll("^_+|_+$", "").toLowerCase(); return identifier(id); }

    /** How a type is called inside another name: JSArray of File is FileArray. */
    static String label(JType t) {
        var own = switch (t.name()) {
            case "double", "java.lang.Double" -> "Number";
            case "boolean", "java.lang.Boolean" -> "Boolean";
            default -> t.simple().startsWith("JS") && t.simple().length() > 2 ? t.simple().substring(2) : t.simple();
        };
        var inner = t.args().isEmpty() ? "" : label(t.args().getLast());
        return inner.equals("Object") || inner.equals("?") ? own : inner + own;
    }
}
