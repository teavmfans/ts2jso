package teavmfans.ts2jso.binding;

import datapotter.datahelper.Data;

/** One version of a binding on Maven Central, and the digest of what it holds. */
@Data
public final class Release extends Release_A {
    String npmVersion;
    Integer revision;
    String output;

    public String version() { return npmVersion + "-" + revision; }
}
