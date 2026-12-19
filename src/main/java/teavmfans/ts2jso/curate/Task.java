package teavmfans.ts2jso.curate;

import module java.base;
import datapotter.datahelper.Data;

/** What one AI step has to reach, kept beside its prompt so that the result is judged by the same numbers. */
@Data
public final class Task extends Task_A {
    String started;
    Integer round = 1;
    /** The ids of the open declarations. */
    List<String> items = List.of();
    List<String> reasons = List.of();
    Integer testsBefore;
    Integer testsWanted;
}
