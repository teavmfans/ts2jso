package teavmfans.ts2jso.ast;

import module java.base;

public record DExport(String doc, Set<Modifier> mods, int line, String name, boolean typeOnly, List<ImportSpec> specs, String from) implements TsDecl {}
