package teavmfans.ts2jso;

import module java.base;
import teavmfans.ts2jso.ast.*;

final class Stats {
    final Map<String, Integer> decls = new TreeMap<>();
    long files, lines, errors, members;

    void add(List<TsDecl> list) {
        for (var d : list) {
            decls.merge(d.getClass().getSimpleName(), 1, Integer::sum);
            switch (d) {
                case DInterface i -> members += i.members().size();
                case DClass k -> members += k.members().size();
                case DNamespace n -> add(n.body());
                case DGlobal g -> add(g.body());
                case DModule m when m.body() != null -> add(m.body());
                default -> {}
            }
        }
    }

    String summary() {
        return files + " files, " + lines + " lines, " + errors + " errors; declarations " + decls + "; interface and class members " + members;
    }
}
