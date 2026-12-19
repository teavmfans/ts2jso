package teavmfans.ts2jso.runtime;

import java.util.List;
import org.teavm.jso.*;

@JSClass(name = "Set")
public class JSSet<T extends JSObject> implements JSObject {
    public JSSet() {}
    public JSSet(JSObject iterable) {}
    @JSProperty("size") public native int size();
    public native JSSet<T> add(T value);
    public native boolean has(T value);
    public native boolean delete(T value);
    public native void clear();
    public List<T> list() { return Js.list(this); }
}
