package teavmfans.ts2jso.model;

import module java.base;
import datapotter.datahelper.Data;

@Data
public final class JMethod extends JMethod_A {
    String id;
    MethodKind kind;
    String name;
    /** Answers with the object it was called on: in a subclass that is the subclass. */
    Boolean self = false;
    String jsName;
    List<String> typeVars = List.of();
    JType returns = JType.VOID;
    List<JParam> params = List.of();
    Boolean varargs = false;
    Boolean isStatic = false;
    Boolean isPrivate = false;
    Boolean topLevel = false;
    /** Declared as a method the object always has: the real runtime can be asked for it. */
    Boolean certain = false;
    /** The Java body of a GLUE method; a class is written {full.Name} and imported by the printer. */
    String body;
    /** The text of an @JSBody native, for the few methods that are one. */
    String script;
    String doc;

    /** Name and erased parameter types: what Java tells overloads apart by. */
    public String key() { return name + params.stream().map(p -> p.type().erased()).collect(Collectors.joining(",", "(", ")")); }

    public String apiText(String owner) {
        return owner + (kind == MethodKind.CONSTRUCTOR ? "" : "." + name) + "(" + params.stream().map(p -> p.type().shortText()).collect(Collectors.joining(", ")) + (varargs ? "..." : "") + ")"
                + (kind == MethodKind.CONSTRUCTOR ? "" : ": " + returns.shortText()) + (isStatic ? " static" : "");
    }
}
