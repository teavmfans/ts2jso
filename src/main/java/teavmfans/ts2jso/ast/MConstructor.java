package teavmfans.ts2jso.ast;

import module java.base;

public record MConstructor(String doc, Set<Modifier> mods, List<Param> params) implements TsMember {}
