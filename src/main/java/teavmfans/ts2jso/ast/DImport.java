package teavmfans.ts2jso.ast;

import module java.base;

public record DImport(String doc, Set<Modifier> mods, int line, String name, boolean typeOnly, String namespaceName, List<ImportSpec> named, String module) implements TsDecl {}
