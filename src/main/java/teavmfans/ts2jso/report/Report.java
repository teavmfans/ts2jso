package teavmfans.ts2jso.report;

import module java.base;
import teavmfans.ts2jso.binding.Json;

/** report.jsonl and the score. */
public final class Report {
    public static final String GENERATED = "generated", SIMPLIFIED = "simplified", SKIPPED = "skipped";
    final List<ReportLine> lines = new ArrayList<>();

    public List<ReportLine> lines() { return lines; }

    public void add(String id, Collection<String> notes, String ts, List<String> java, Integer line) {
        lines.add(new ReportLine().id(id).status(notes.isEmpty() ? GENERATED : SIMPLIFIED).reasons(notes.stream().sorted().toList()).ts(ts).java(java).line(line));
    }

    public void skip(String id, String reason, String ts, Integer line) { lines.add(new ReportLine().id(id).status(SKIPPED).reasons(List.of(reason)).ts(ts).line(line)); }

    public long count(String status) { return lines.stream().filter(l -> l.status().equals(status)).count(); }
    public String score() { return GENERATED + " " + count(GENERATED) + ", " + SIMPLIFIED + " " + count(SIMPLIFIED) + ", " + SKIPPED + " " + count(SKIPPED); }

    public Map<String, Long> reasons() {
        return lines.stream().flatMap(l -> l.reasons().stream().map(r -> l.status() + " " + r)).collect(Collectors.groupingBy(r -> r, TreeMap::new, Collectors.counting()));
    }

    public String jsonl() {
        return lines.stream().sorted(Comparator.comparing((ReportLine l) -> l.id()).thenComparing(l -> String.valueOf(l.ts()))).map(Json::line).collect(Collectors.joining("\n", "", "\n"));
    }

}
