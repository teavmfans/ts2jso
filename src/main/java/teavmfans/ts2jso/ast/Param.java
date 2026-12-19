package teavmfans.ts2jso.ast;

import module java.base;

public record Param(Set<Modifier> mods, String name, TsType type, boolean optional, boolean rest) {}
