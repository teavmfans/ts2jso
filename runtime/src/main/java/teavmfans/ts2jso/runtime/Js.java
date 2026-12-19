package teavmfans.ts2jso.runtime;

import java.util.*;
import java.util.function.Function;
import org.teavm.jso.*;
import org.teavm.jso.core.*;

/** Access to JavaScript values where a plain JSO method is not enough: JavaScript {@code undefined} always arrives as Java {@code null}. */
public final class Js {
    private Js() {}

    @JSBody(params = {"o", "name"}, script = "var v = o[name]; return v === undefined ? null : v;")
    public static native <T extends JSObject> T get(JSObject o, String name);

    @JSBody(params = {"o", "name", "value"}, script = "o[name] = value;")
    public static native void set(JSObject o, String name, JSObject value);

    @JSBody(params = {"o", "name", "args"}, script = "var r = o[name].apply(o, args); return r === undefined ? null : r;")
    public static native <T extends JSObject> T call(JSObject o, String name, JSObject... args);

    @JSBody(params = {"o", "name"}, script = "return name in o;")
    public static native boolean has(JSObject o, String name);

    @JSBody(params = {"o", "name"}, script = "delete o[name];")
    public static native void remove(JSObject o, String name);

    /** The value itself, or {@code null} when it is {@code undefined}. */
    @JSBody(params = "v", script = "return v === undefined ? null : v;")
    public static native <T extends JSObject> T orNull(JSObject v);

    public static JSObject of(String v) { return JSString.valueOf(v); }
    public static JSObject of(double v) { return JSNumber.valueOf(v); }
    public static JSObject of(boolean v) { return JSBoolean.valueOf(v); }
    public static JSObject of(JSObject v) { return v; }
    public static JSObject of(JSUnion v) { return v == null ? null : v.toJs(); }

    @JSBody(params = "v", script = "return v === undefined ? null : v;")
    public static native String str(JSObject v);

    /** Calls a method whose last parameters are a list. */
    public static <T extends JSObject> T callRest(JSObject o, String name, JSObject[] rest, JSObject... first) {
        var all = new JSObject[first.length + rest.length];
        System.arraycopy(first, 0, all, 0, first.length);
        System.arraycopy(rest, 0, all, first.length, rest.length);
        return call(o, name, all);
    }

    public static JSObject[] all(String... vs) {
        var out = new JSObject[vs.length];
        for (var i = 0; i < vs.length; i++) out[i] = of(vs[i]);
        return out;
    }

    public static JSObject[] all(double... vs) {
        var out = new JSObject[vs.length];
        for (var i = 0; i < vs.length; i++) out[i] = of(vs[i]);
        return out;
    }

    public static JSObject[] all(JSObject... vs) { return vs; }

    /** Each element converted, for a list of callbacks. */
    public static <T> JSObject[] each(T[] vs, Function<T, JSObject> to) {
        var out = new JSObject[vs.length];
        for (var i = 0; i < vs.length; i++) out[i] = to.apply(vs[i]);
        return out;
    }

    public static Integer integer(JSObject v) { return Is.missing(v) ? null : (Integer) ((JSNumber) v).intValue(); }
    public static Double num(JSObject v) { return Is.missing(v) ? null : ((JSNumber) v).doubleValue(); }
    public static Boolean bool(JSObject v) { return Is.missing(v) ? null : ((JSBoolean) v).booleanValue(); }

    @JSBody(params = "o", script = "return o[Symbol.iterator]();")
    public static native <T extends JSObject> JSIterator<T> iterator(JSObject o);

    @JSBody(params = "o", script = "return o[Symbol.asyncIterator]();")
    public static native <T extends JSObject> JSAsyncIterator<T> asyncIterator(JSObject o);

    @JSBody(params = "o", script = "o[Symbol.dispose]();")
    public static native void dispose(JSObject o);

    public static <T extends JSObject> List<T> list(JSObject iterable) {
        var out = new ArrayList<T>();
        JSIterator<T> it = iterator(iterable);
        for (var r = it.next(); !r.done(); r = it.next()) out.add(r.value());
        return out;
    }
}
