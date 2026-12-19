package teavmfans.ts2jso.runtime;

import org.teavm.jso.*;
import org.teavm.jso.core.JSBigInt;
import org.teavm.jso.typedarrays.*;

@JSClass
public class BigUint64Array extends TypedArray {
    public BigUint64Array(int length) {}
    public BigUint64Array(ArrayBuffer buffer) {}
    @JSIndexer public native JSBigInt get(int index);
    @JSIndexer public native void set(int index, JSBigInt value);
}
