package teavmfans.ts2jso.lower;

import module java.base;
import teavmfans.ts2jso.ast.TsType;

/** A type as the set of its members, null and undefined taken out; {@code alias} is the id of the union alias it was written as, if any. */
public record Norm(List<TsType> types, boolean isNull, boolean isUndefined, String alias) {
    public boolean missing() { return isNull || isUndefined; }
    public boolean single() { return types.size() == 1; }
    public TsType first() { return types.getFirst(); }
}
