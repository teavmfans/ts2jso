package teavmfans.ts2jso.scope;

import module java.base;

/**
 * Declaration ids as the generator keeps them and as people read and write them. A package's own module has ids like
 * {@code prosemirror-model#Node.attrs}; the run's first package leaves its name out: {@code Node.attrs}.
 */
public final class Ids {
    final String first;
    final List<String> others;

    public Ids(List<Library> own) {
        this.first = own.getFirst().prefix();
        this.others = own.stream().skip(1).map(Library::prefix).filter(p -> !p.isEmpty()).toList();
    }

    /** What the ids of each own package begin with. */
    public List<String> prefixes() { return Stream.concat(Stream.of(first), others.stream()).toList(); }

    public String full(String id) { return first.isEmpty() || id.startsWith(first) || id.startsWith("(globals)") || others.stream().anyMatch(id::startsWith) ? id : first + id; }
    public String shown(String id) { return !first.isEmpty() && id.startsWith(first) ? id.substring(first.length()) : id; }

    /** For a line of text that holds an id after a space. */
    public String shownIn(String line) { return first.isEmpty() ? line : line.replace(" " + first, " "); }
}
