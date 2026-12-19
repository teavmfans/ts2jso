package teavmfans.ts2jso.model;

import module java.base;
import datapotter.datahelper.Data;

/** One generated Java file. */
@Data
public final class JDecl extends JDecl_A {
    String id;
    DeclKind kind;
    String pkg;
    String name;
    String jsName;
    String module;
    /** A class TypeScript declares without saying where its constructor is: no runtime test, no {@code new}. */
    Boolean transparent = false;
    Boolean isAbstract = false;
    /** An object made by the caller: gets {@code create()} and writers that chain. */
    Boolean data = false;
    List<String> typeVars = List.of();
    JType superClass;
    List<JType> interfaces = new ArrayList<>();
    List<JMethod> methods = new ArrayList<>();
    List<JCase> cases = new ArrayList<>();
    /** A callback type with parameters that JavaScript may leave out: how many there are in all. Java gets null for those. */
    Integer fillsUpTo;
    /** A callback type that can be turned into a JavaScript function: the class that does it. */
    String converter;
    JType constantType = JType.STRING;
    List<JConstant> constants = new ArrayList<>();
    String doc;
    Integer line;

    public String fullName() { return pkg + "." + name; }
    public JType type() { return JType.of(fullName(), typeVars.stream().map(v -> JType.of(v)).toList()); }
    public boolean isInterface() { return kind == DeclKind.INTERFACE || kind == DeclKind.FUNCTOR || kind == DeclKind.UNION; }
}
