package teavmfans.ts2jso.runtime;

import org.teavm.jso.JSObject;
import org.teavm.jso.core.*;

/** A JavaScript object used as a dictionary: TypeScript's {@code Record<string, T>}. */
public interface JSRecord<T extends JSObject> extends JSObject {
    static <T extends JSObject> JSRecord<T> create() { return JSObjects.create(); }

    /** A record of strings from keys and values in turn: {@code JSRecord.of("a", "1", "b", "2")}. */
    static JSRecord<JSString> of(String... keysAndValues) {
        JSRecord<JSString> r = create();
        for (var i = 0; i < keysAndValues.length; i += 2) r.put(keysAndValues[i], JSString.valueOf(keysAndValues[i + 1]));
        return r;
    }

    default T get(String key) { return Js.get(this, key); }
    default JSRecord<T> put(String key, T value) { Js.set(this, key, value); return this; }
    default boolean has(String key) { return Js.has(this, key); }
    default JSRecord<T> remove(String key) { Js.remove(this, key); return this; }
    default String[] keys() { return JSObjects.keys(this); }
}
