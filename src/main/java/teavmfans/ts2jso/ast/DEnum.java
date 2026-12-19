package teavmfans.ts2jso.ast;

import module java.base;

public record DEnum(String doc, Set<Modifier> mods, int line, String name, List<EnumMember> members) implements TsDecl {}
