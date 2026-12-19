package teavmfans.ts2jso.runtime;

import org.teavm.jso.JSObject;

/** TypeScript's {@code AsyncIterable<T>}. */
public interface JSAsyncIterable<T extends JSObject> extends JSObject {
    default JSAsyncIterator<T> asyncIterator() { return Js.asyncIterator(this); }
}
