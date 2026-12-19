package teavmfans.ts2jso.binding;

import com.fasterxml.jackson.annotation.JsonProperty;
import datapotter.datahelper.Data;

/** One npm package of a binding: its exact version, its declaration file and the Java package for it. */
@Data
public final class NpmPackage extends NpmPackage_A {
    String npm;
    String version;
    String types = "index.d.ts";
    @JsonProperty("package") String pkg;
}
