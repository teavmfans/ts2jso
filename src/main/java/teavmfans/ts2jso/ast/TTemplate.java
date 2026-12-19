package teavmfans.ts2jso.ast;

import module java.base;

public record TTemplate(List<String> texts, List<TsType> types) implements TsType {}
