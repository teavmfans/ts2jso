package teavmfans.ts2jso.ast;

import module java.base;

public record DClass(String doc, Set<Modifier> mods, int line, String name, List<TypeParam> typeParams, TsType superClass, List<TsType> implementsTypes, List<TsMember> members) implements TsDecl {}
