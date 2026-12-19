package teavmfans.ts2jso.ast;

import module java.base;

public record TTuple(List<TupleElem> elements) implements TsType {}
