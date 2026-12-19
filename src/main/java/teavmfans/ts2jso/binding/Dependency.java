package teavmfans.ts2jso.binding;

import module java.base;

/** The binding of another package as this run made it: the same Java as in its own run, or the names would not fit. */
public record Dependency(Binding binding, SortedMap<String, String> java) {}
