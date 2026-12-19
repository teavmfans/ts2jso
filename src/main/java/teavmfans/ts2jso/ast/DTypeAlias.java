package teavmfans.ts2jso.ast;

import module java.base;

public record DTypeAlias(String doc, Set<Modifier> mods, int line, String name, List<TypeParam> typeParams, TsType type) implements TsDecl {}
