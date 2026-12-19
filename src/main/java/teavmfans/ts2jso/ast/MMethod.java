package teavmfans.ts2jso.ast;

import module java.base;

public record MMethod(String doc, Set<Modifier> mods, String name, NameKind nameKind, boolean optional, TFunction sig) implements TsMember {}
