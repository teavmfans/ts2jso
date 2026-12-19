package teavmfans.ts2jso.ast;

import module java.base;

public record TFunction(List<TypeParam> typeParams, List<Param> params, TsType returns, boolean construct, boolean isAbstract) implements TsType {}
