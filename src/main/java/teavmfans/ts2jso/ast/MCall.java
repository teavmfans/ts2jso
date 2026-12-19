package teavmfans.ts2jso.ast;

import module java.base;

public record MCall(String doc, TFunction sig) implements TsMember {}
