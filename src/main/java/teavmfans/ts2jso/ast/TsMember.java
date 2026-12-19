package teavmfans.ts2jso.ast;

public sealed interface TsMember permits MProperty, MMethod, MCall, MConstruct, MIndex, MGetter, MSetter, MConstructor {}
