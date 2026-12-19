package teavmfans.ts2jso.binding;

import module java.base;
import teavmfans.ts2jso.model.JDecl;
import teavmfans.ts2jso.patch.Rules;
import teavmfans.ts2jso.report.Report;
import teavmfans.ts2jso.scope.Ids;

/** One run of the generator, still in memory: Java files by path, the report and the list of signatures. */
public record Generation(SortedMap<String, String> java, List<JDecl> decls, Report report, String api, Rules rules, Map<String, String> integrity, List<Dependency> dependencies, Ids ids, List<NpmPackage> packages) {
    public Score score() { return Score.of(report); }
}
