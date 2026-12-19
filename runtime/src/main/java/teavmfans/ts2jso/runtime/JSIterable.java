package teavmfans.ts2jso.runtime;

import java.util.List;
import org.teavm.jso.JSObject;

/** TypeScript's {@code Iterable<T>}. In Java: {@code for (var x : iterable.list())}. */
public interface JSIterable<T extends JSObject> extends JSObject {
    default JSIterator<T> iterator() { return Js.iterator(this); }
    default List<T> list() { return Js.list(this); }
}
