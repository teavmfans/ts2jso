package teavmfans.ts2jso.patch;

/** What one library needs beyond the general rules. Implemented by the Java file in a binding's patch folder; ts2jso compiles and runs it itself. */
public interface LibraryPatch {
    void apply(Patcher p);
}
