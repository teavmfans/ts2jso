package teavmfans.ts2jso.map;

import teavmfans.ts2jso.model.JType;

/** A type of values that come from JavaScript: its Java type, and the conversion around the raw value ({@code %s}), null when TeaVM alone gets it right. */
record Read(JType type, String glue) {
    static final String JS = "{teavmfans.ts2jso.runtime.Js}";

    /** The conversion to use when the raw value was fetched by a helper and is a plain JSObject. */
    String fromRaw() {
        if (glue != null) return glue;
        return switch (type.name()) {
            case "java.lang.String" -> JS + ".str(%s)";
            case "double" -> JS + ".num(%s)";
            case "boolean" -> JS + ".bool(%s)";
            case "int" -> JS + ".num(%s).intValue()";
            default -> "%s";
        };
    }
}
