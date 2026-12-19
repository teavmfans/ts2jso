package teavmfans.ts2jso.ast;

import module java.base;

public record TypeParam(Set<Modifier> mods, String name, TsType constraint, TsType defaultType) {}
