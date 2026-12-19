package teavmfans.ts2jso.ast;

import module java.base;

public record DExportStar(String doc, Set<Modifier> mods, int line, String name, String from) implements TsDecl {}
