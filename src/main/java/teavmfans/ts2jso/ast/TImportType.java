package teavmfans.ts2jso.ast;

import module java.base;

public record TImportType(boolean typeof, String module, String qualifier, List<TsType> args) implements TsType {}
