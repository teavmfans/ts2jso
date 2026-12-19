package teavmfans.ts2jso.binding;

import module java.base;

/** Lines of a patch that match nothing in this version of the library. */
public final class StalePatch extends RuntimeException {
    public StalePatch(List<String> lines) { super("stale patch, these match no declaration:\n  " + String.join("\n  ", lines)); }
}
