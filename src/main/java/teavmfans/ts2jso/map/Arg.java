package teavmfans.ts2jso.map;

import teavmfans.ts2jso.model.JType;

/** One parameter of one overload. {@code constant} is a string the generated method passes by itself. */
record Arg(String name, JType type, String constant, boolean rest) {}
