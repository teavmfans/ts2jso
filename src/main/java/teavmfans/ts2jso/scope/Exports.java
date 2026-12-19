package teavmfans.ts2jso.scope;

import module java.base;
import teavmfans.ts2jso.ast.*;
import teavmfans.ts2jso.ast.Modifier;

/** What a module makes visible. One that has no export list and no default makes everything visible, as TypeScript has it. */
final class Exports {
    record From(String module, String name) {}

    /** Local name by exported name. */
    final Map<String, String> local = new LinkedHashMap<>();
    final Map<String, From> passedOn = new LinkedHashMap<>();
    final List<String> stars = new ArrayList<>();
    /** Local names exported as types only: they do not exist at run time. */
    final Set<String> typesOnly = new HashSet<>();
    boolean explicit;

    void see(TsDecl d) {
        switch (d) {
            case DExport e -> {
                explicit = true;
                e.specs().forEach(s -> {
                    var as = s.alias() == null ? s.name() : s.alias();
                    if (e.from() != null) { passedOn.put(as, new From(e.from(), s.name())); return; }
                    local.put(as, s.name());
                    if (e.typeOnly() || s.typeOnly()) typesOnly.add(s.name());
                });
            }
            case DExportAssign a when a.isDefault() -> { explicit = true; local.put("default", a.name().trim()); }
            case DExportStar s when s.name() == null -> stars.add(s.from());
            default -> { if (d.mods().contains(Modifier.EXPORT) && d.name() != null) local.put(d.mods().contains(Modifier.DEFAULT) ? "default" : d.name(), d.name()); }
        }
    }

    /** The name a local declaration has outside; its own when nothing else is said, "default" only when it has no other. */
    String nameOf(String own) {
        if (own.equals(local.get(own))) return own;
        return local.entrySet().stream().filter(e -> e.getValue().equals(own)).map(Map.Entry::getKey).sorted(Comparator.comparing("default"::equals)).findFirst().orElse(own);
    }

    boolean isValue(String own) { return !explicit || local.containsValue(own) && !typesOnly.contains(own); }
}
