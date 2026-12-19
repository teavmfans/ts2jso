package teavmfans.ts2jso.runtime;

import org.teavm.jso.JSProperty;
import org.teavm.jso.core.*;

/** What a regular expression found: TypeScript's {@code RegExpMatchArray}. The whole match is group 0. */
public interface JSRegExpMatch extends JSArrayReader<JSString> {
    @JSProperty("index") int index();
    @JSProperty("input") String input();

    /** The text of a group; null when the group took no part in the match. */
    default String group(int i) { return Js.str(get(i)); }
}
