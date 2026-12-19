package teavmfans.ts2jso.ast;

import module java.base;

public record DNamespace(String doc, Set<Modifier> mods, int line, String name, List<TsDecl> body) implements TsDecl {}
