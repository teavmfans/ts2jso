package teavmfans.ts2jso.ast;

import module java.base;

public record MSetter(String doc, Set<Modifier> mods, String name, NameKind nameKind, Param param) implements TsMember {}
