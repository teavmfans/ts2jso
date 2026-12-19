package teavmfans.ts2jso.ast;

public record TMapped(String key, TsType in, TsType as, TsType value, String readonlyMod, String optionalMod) implements TsType {}
