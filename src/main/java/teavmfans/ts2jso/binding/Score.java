package teavmfans.ts2jso.binding;

import module java.base;
import datapotter.datahelper.Data;
import teavmfans.ts2jso.report.Report;

/** The numbers a binding is judged by. Declarations the real runtime does not have are counted apart: leaving them out is right. */
@Data
public final class Score extends Score_A {
    Long generated;
    Long simplified;
    Long skipped;
    Long absent;
    Integer conformance;
    Integer tests;

    static Score of(Report r) {
        var absent = r.lines().stream().filter(l -> l.reasons().contains("absent-at-runtime")).count();
        return new Score().generated(r.count(Report.GENERATED)).simplified(r.count(Report.SIMPLIFIED)).skipped(r.count(Report.SKIPPED) - absent).absent(absent);
    }

    long all() { return generated + simplified + skipped; }

    /** What got worse since another score, as shares, because a new library version changes the counts. */
    public List<String> worseThan(Score old) {
        var out = new ArrayList<String>();
        if (old == null) return out;
        if (skipped * old.all() > old.skipped * all()) out.add("skipped went from " + old.skipped + " of " + old.all() + " to " + skipped + " of " + all());
        if ((skipped + simplified) * old.all() > (old.skipped + old.simplified) * all()) out.add("not fully generated went from " + (old.skipped + old.simplified) + " of " + old.all() + " to " + (skipped + simplified) + " of " + all());
        if (old.tests != null && tests != null && tests < old.tests) out.add("passing tests went from " + old.tests + " to " + tests);
        return out;
    }

    public String text() {
        return "generated " + generated + ", simplified " + simplified + ", skipped " + skipped + ", absent at run time " + absent
                + (conformance == null ? "" : ", conformance " + conformance) + (tests == null ? "" : ", tests " + tests);
    }
}
