package teavmfans.ts2jso.model;

import datapotter.datahelper.Data;

/** One member of a union: the record's name, its value type, and the test that recognises it (null for the member left over). */
@Data
public final class JCase extends JCase_A {
    String name;
    JType type;
    String test;
}
