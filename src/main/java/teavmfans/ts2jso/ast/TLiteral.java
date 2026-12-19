package teavmfans.ts2jso.ast;

public record TLiteral(LitKind kind, String value) implements TsType {}
