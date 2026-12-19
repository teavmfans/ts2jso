package teavmfans.ts2jso.report;

import module java.base;
import teavmfans.ts2jso.binding.Json;
import teavmfans.ts2jso.scope.Ids;

/** report.jsonl and the score. */
public final class Report {
    public static final String GENERATED = "generated", SIMPLIFIED = "simplified", SKIPPED = "skipped";
    final Ids ids;
    final List<ReportLine> lines = new ArrayList<>();
    boolean muted;

    public Report(Ids ids) { this.ids = ids; }

    /** Nothing is written down while a library of another binding is made: its own report has it. */
    public void muted(boolean muted) { this.muted = muted; }

    void line(ReportLine l) { if (!muted) lines.add(l.id(ids.shown(l.id()))); }

    public List<ReportLine> lines() { return lines; }

    public void add(String id, Collection<String> notes, String ts, List<String> java, Integer line) {
        line(new ReportLine().id(id).status(notes.isEmpty() ? GENERATED : SIMPLIFIED).reasons(notes.stream().sorted().toList()).ts(ts).java(java).line(line));
    }

    public void skip(String id, String reason, String ts, Integer line) { line(new ReportLine().id(id).status(SKIPPED).reasons(List.of(reason)).ts(ts).line(line)); }

    public long count(String status) { return lines.stream().filter(l -> l.status().equals(status)).count(); }
    public String score() { return GENERATED + " " + count(GENERATED) + ", " + SIMPLIFIED + " " + count(SIMPLIFIED) + ", " + SKIPPED + " " + count(SKIPPED); }

    public Map<String, Long> reasons() {
        return lines.stream().flatMap(l -> l.reasons().stream().map(r -> l.status() + " " + r)).collect(Collectors.groupingBy(r -> r, TreeMap::new, Collectors.counting()));
    }

    public String jsonl() {
        return lines.stream().sorted(Comparator.comparing((ReportLine l) -> l.id()).thenComparing(l -> String.valueOf(l.ts()))).map(Json::line).collect(Collectors.joining("\n", "", "\n"));
    }

}
