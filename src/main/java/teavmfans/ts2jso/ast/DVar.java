package teavmfans.ts2jso.ast;

import module java.base;

public record DVar(String doc, Set<Modifier> mods, int line, String name, String kind, TsType type, String init) implements TsDecl {}
