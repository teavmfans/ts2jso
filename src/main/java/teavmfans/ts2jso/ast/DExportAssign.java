package teavmfans.ts2jso.ast;

import module java.base;

public record DExportAssign(String doc, Set<Modifier> mods, int line, String name, boolean isDefault) implements TsDecl {}
