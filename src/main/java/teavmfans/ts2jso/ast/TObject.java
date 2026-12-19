package teavmfans.ts2jso.ast;

import module java.base;

public record TObject(List<TsMember> members) implements TsType {}
