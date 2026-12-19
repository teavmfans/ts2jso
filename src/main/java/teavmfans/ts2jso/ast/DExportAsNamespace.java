package teavmfans.ts2jso.ast;

import module java.base;

public record DExportAsNamespace(String doc, Set<Modifier> mods, int line, String name) implements TsDecl {}
