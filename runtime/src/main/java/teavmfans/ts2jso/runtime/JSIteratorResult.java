package teavmfans.ts2jso.runtime;

import org.teavm.jso.JSObject;

public interface JSIteratorResult<T extends JSObject> extends JSObject {
    default boolean done() { return Boolean.TRUE.equals(Js.bool(Js.get(this, "done"))); }
    default T value() { return Js.get(this, "value"); }
}
