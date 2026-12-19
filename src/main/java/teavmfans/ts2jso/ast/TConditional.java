package teavmfans.ts2jso.ast;

public record TConditional(TsType check, TsType extendsType, TsType then, TsType otherwise) implements TsType {}
