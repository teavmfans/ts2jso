package teavmfans.ts2jso.report;

import module java.base;
import datapotter.datahelper.Data;

/** One declaration or member: what became of it and why. */
@Data
public final class ReportLine extends ReportLine_A {
    String id;
    String status;
    List<String> reasons = List.of();
    /** Set by a patch line: why the reasons above are fine here. */
    String accepted;
    String ts;
    List<String> java = List.of();
    Integer line;
}
