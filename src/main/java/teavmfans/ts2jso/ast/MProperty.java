package teavmfans.ts2jso.ast;

import module java.base;

public record MProperty(String doc, Set<Modifier> mods, String name, NameKind nameKind, boolean optional, TsType type) implements TsMember {}
