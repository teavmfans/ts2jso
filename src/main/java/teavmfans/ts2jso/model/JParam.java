package teavmfans.ts2jso.model;

import datapotter.datahelper.Data;

@Data
public final class JParam extends JParam_A {
    String name;
    JType type;

    public static JParam of(String name, JType type) {
        var p = new JParam();
        p.name = name;
        p.type = type;
        return p;
    }
}
