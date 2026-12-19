package teavmfans.ts2jso.runtime;

import org.teavm.jso.JSObject;

/** TypeScript's {@code Disposable}: {@code dispose()} calls {@code [Symbol.dispose]()}. */
public interface JSDisposable extends JSObject {
    default void dispose() { Js.dispose(this); }
}
