package teavmfans.ts2jso.ast;

import module java.base;

public record TRef(String name, List<TsType> args) implements TsType {}
