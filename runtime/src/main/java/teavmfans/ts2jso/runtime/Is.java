package teavmfans.ts2jso.runtime;

import org.teavm.jso.*;

/** Runtime tests on JavaScript values, used to tell the members of a union apart. */
public final class Is {
    private Is() {}

    @JSBody(params = "v", script = "return v === undefined || v === null;")
    public static native boolean missing(JSObject v);

    @JSBody(params = "v", script = "return typeof v === 'string';")
    public static native boolean string(JSObject v);

    @JSBody(params = "v", script = "return typeof v === 'number';")
    public static native boolean number(JSObject v);

    @JSBody(params = "v", script = "return typeof v === 'boolean';")
    public static native boolean bool(JSObject v);

    @JSBody(params = "v", script = "return typeof v === 'bigint';")
    public static native boolean bigint(JSObject v);

    @JSBody(params = "v", script = "return typeof v === 'symbol';")
    public static native boolean symbol(JSObject v);

    @JSBody(params = "v", script = "return typeof v === 'function';")
    public static native boolean function(JSObject v);

    @JSBody(params = "v", script = "return Array.isArray(v);")
    public static native boolean array(JSObject v);

    @JSBody(params = "v", script = "return ArrayBuffer.isView(v);")
    public static native boolean view(JSObject v);

    /** A node of a document, whichever window or DOM library made it. */
    @JSBody(params = "v", script = "return Object(v) === v && typeof v.nodeType === 'number';")
    public static native boolean node(JSObject v);

    @JSBody(params = "v", script = "return Object(v) === v && v.nodeType === 1;")
    public static native boolean element(JSObject v);

    @JSBody(params = "v", script = "return Object(v) === v && v.nodeType === 3;")
    public static native boolean text(JSObject v);

    @JSBody(params = "v", script = "return Object(v) === v && v.nodeType === 9;")
    public static native boolean document(JSObject v);

    @JSBody(params = "v", script = "return Object(v) === v && v.nodeType === 11;")
    public static native boolean fragment(JSObject v);

    @JSBody(params = "v", script = "return Object(v) === v && Symbol.iterator in v;")
    public static native boolean iterable(JSObject v);

    @JSBody(params = "v", script = "return Object(v) === v && Symbol.asyncIterator in v;")
    public static native boolean asyncIterable(JSObject v);

    @JSBody(params = {"v", "name", "tag"}, script = "return Object(v) === v && v[name] === tag;")
    public static native boolean tagged(JSObject v, String name, String tag);

    @JSBody(params = {"v", "name", "tag"}, script = "return Object(v) === v && v[name] === tag;")
    public static native boolean tagged(JSObject v, String name, double tag);

    @JSBody(params = {"v", "name", "tag"}, script = "return Object(v) === v && v[name] === !!tag;")
    public static native boolean tagged(JSObject v, String name, boolean tag);

    @JSBody(params = "v", script = "return v === null ? 'null' : typeof v;")
    static native String describe(JSObject v);

    /** The error for a value that is none of the members its TypeScript declaration allows. */
    public static IllegalArgumentException unexpected(String type, JSObject v) {
        return new IllegalArgumentException("not a " + type + ": " + describe(v));
    }
}
