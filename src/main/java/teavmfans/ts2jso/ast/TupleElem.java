package teavmfans.ts2jso.ast;

import module java.base;

public record TupleElem(String name, TsType type, boolean optional, boolean rest) {}
