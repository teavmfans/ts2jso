package teavmfans.ts2jso.runtime;

import org.teavm.jso.JSObject;

/** TypeScript's {@code Iterator<T>} and {@code IterableIterator<T>}. */
public interface JSIterator<T extends JSObject> extends JSIterable<T> {
    JSIteratorResult<T> next();
}
