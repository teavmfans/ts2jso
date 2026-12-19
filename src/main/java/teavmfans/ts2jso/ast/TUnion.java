package teavmfans.ts2jso.ast;

import module java.base;

public record TUnion(List<TsType> types) implements TsType {}
