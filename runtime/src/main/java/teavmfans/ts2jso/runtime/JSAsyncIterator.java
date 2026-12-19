package teavmfans.ts2jso.runtime;

import org.teavm.jso.JSObject;
import org.teavm.jso.core.JSPromise;

/** TypeScript's {@code AsyncIterator<T>} and {@code AsyncIterableIterator<T>}. */
public interface JSAsyncIterator<T extends JSObject> extends JSAsyncIterable<T> {
    JSPromise<JSIteratorResult<T>> next();
}
