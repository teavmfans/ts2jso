package teavmfans.ts2jso.ast;

public record TInfer(String name, TsType constraint) implements TsType {}
