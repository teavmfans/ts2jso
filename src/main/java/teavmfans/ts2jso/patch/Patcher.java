package teavmfans.ts2jso.patch;

import module java.base;
import teavmfans.ts2jso.ast.TsDecl;
import teavmfans.ts2jso.model.JDecl;
import teavmfans.ts2jso.scope.Ids;

/**
 * The words a patch is written in. Every id is the one report.jsonl shows: {@code Type}, {@code Type.member}, {@code Type::staticMember},
 * {@code Type.new} and {@code Type.member(string, number?)} for one overload; a global function is {@code (globals).name}.
 */
public final class Patcher {
    final Rules rules = new Rules();
    final Ids ids;
    final List<UnaryOperator<List<TsDecl>>> afterParse = new ArrayList<>();
    final List<Consumer<List<JDecl>>> afterModel = new ArrayList<>();

    public Patcher(Ids ids) { this.ids = ids; }

    public Rules rules() { return rules; }
    public Ids ids() { return ids; }
    public TypePatch type(String id) { return new TypePatch(rules, ids.full(id)); }
    public MemberPatch member(String id) { return new MemberPatch(rules, ids.full(id)); }
    public UnionPatch union(String id) { return new UnionPatch(rules, ids.full(id)); }

    /** Every number of the library is a whole one (positions, sizes, counts): int instead of double. The exceptions say {@code fractions()}. */
    public void wholeNumbers() { ids.prefixes().forEach(p -> rules.put(Rules.WHOLE, p, "true")); }

    /** For what the words do not cover: change the TypeScript tree before anything is made of it. */
    public void afterParse(UnaryOperator<List<TsDecl>> change) { afterParse.add(change); }

    /** For what the words do not cover: change the Java types before they are written. */
    public void afterModel(Consumer<List<JDecl>> change) { afterModel.add(change); }

    public List<TsDecl> parsed(List<TsDecl> decls) {
        for (var f : afterParse) decls = f.apply(decls);
        return decls;
    }

    public void modelled(List<JDecl> decls) { afterModel.forEach(f -> f.accept(decls)); }
}
