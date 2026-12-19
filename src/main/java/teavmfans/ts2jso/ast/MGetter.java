package teavmfans.ts2jso.ast;

import module java.base;

public record MGetter(String doc, Set<Modifier> mods, String name, NameKind nameKind, TsType type) implements TsMember {}
