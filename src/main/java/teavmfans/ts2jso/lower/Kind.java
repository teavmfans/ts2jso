package teavmfans.ts2jso.lower;

/** What a TypeScript name becomes in Java. INLINE aliases have no Java type of their own; VALUE is only functions and variables. */
public enum Kind { CLASS, INTERFACE, FUNCTOR, UNION, LITERALS, ENUM, INLINE, VALUE, NAMESPACE }
