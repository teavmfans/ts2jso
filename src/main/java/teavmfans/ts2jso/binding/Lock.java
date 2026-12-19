package teavmfans.ts2jso.binding;

import module java.base;
import datapotter.datahelper.Data;

/** binding.lock.json: what the last run read and made. */
@Data
public final class Lock extends Lock_A {
    String npm;
    String version;
    /** npm's own sha512 of the package file. */
    String integrity;
    /** The same for the packages in the same artifact, by "name version". */
    Map<String, String> together = new TreeMap<>();
    /** The bindings this one stands on, by artifact, in the version it was made with. */
    Map<String, String> dependencies = new TreeMap<>();
    String generator;
    /** sha256 of everything in patch/ and src/main/java. */
    String patch;
    /** sha256 of the Java that ships: generated and hand-written. */
    String output;
    /** The {@link #output} that last passed the whole check; only that may be released. */
    String checked;
    Integer files;
    /** The last score that passed the check; the next one may not be worse. */
    Score score;
    /** The revisions released for each npm version, oldest first. */
    List<Release> releases = new ArrayList<>();
}
