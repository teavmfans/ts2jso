package teavmfans.ts2jso.ast;

import module java.base;

public record DInterface(String doc, Set<Modifier> mods, int line, String name, List<TypeParam> typeParams, List<TsType> heritage, List<TsMember> members) implements TsDecl {}
