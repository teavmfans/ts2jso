package teavmfans.ts2jso.ast;

import module java.base;

public record TIntersection(List<TsType> types) implements TsType {}
