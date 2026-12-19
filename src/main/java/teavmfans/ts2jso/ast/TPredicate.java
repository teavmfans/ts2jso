package teavmfans.ts2jso.ast;

public record TPredicate(String param, TsType type, boolean asserts) implements TsType {}
