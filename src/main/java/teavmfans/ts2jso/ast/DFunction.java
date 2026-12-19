package teavmfans.ts2jso.ast;

import module java.base;

public record DFunction(String doc, Set<Modifier> mods, int line, String name, TFunction sig) implements TsDecl {}
