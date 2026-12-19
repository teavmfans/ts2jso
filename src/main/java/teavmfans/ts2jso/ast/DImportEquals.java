package teavmfans.ts2jso.ast;

import module java.base;

public record DImportEquals(String doc, Set<Modifier> mods, int line, String name, String module, String ref) implements TsDecl {}
