package teavmfans.ts2jso.ast;

import module java.base;

public record MIndex(String doc, Set<Modifier> mods, List<Param> params, TsType type) implements TsMember {}
