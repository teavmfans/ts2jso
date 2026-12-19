A patch is one Java class in `patch/` (default package, any name) that implements `LibraryPatch`. Ids are those of the open items: `Type`, `Type.member`, `Type.member(string, number?)` for one overload, `Type::member` for a static one, `Type.new` for the constructor, `(globals).name` for a global function. Copy ids from the list above: an overload is named by its parameter types as TypeScript writes them, and where two have the same ones, the later also by its return type (`Type.member(string): number`). A line whose id matches nothing stops the run.

```java
import teavmfans.ts2jso.patch.*;

public final class Patch implements LibraryPatch {
    public void apply(Patcher p) {
        p.member("WebSocket.readyState").asInt();
    }
}
```

- `p.type(id)`
  - `.javaName("Name")`: another Java name.
  - `.skip("why")`: leave the type out.
  - `.keepTypeParams("T", "U")`: keep type parameters although TypeScript gives them a default.
  - `.noConstructor()`: declared as a class, but no such name exists at run time: no `new`, no `instanceof`.
  - `.runtimeName("crypto.DigestStream")`: where the class really is.
  - `.accept("why")`: looked at, fine as generated.
- `p.member(id)`
  - `.javaName("name")`: another Java name. Giving overloads different names keeps each one's own return type.
  - `.skip("why")`: leave the member out.
  - `.asInt()`: a number that is always whole: `int` instead of `double`.
  - `.type("typescript")`: another type than the declared one, written in TypeScript; for a method the whole signature, `(task: () => void) => void`.
  - `.runtimeName("public")`: the real JavaScript name.
  - `.accept("why")`: looked at, fine as generated.
- `p.union(id)`
  - `.discriminant("kind")`: the property that tells the members apart.
- `p.afterParse(declarations -> ...)` and `p.afterModel(javaTypes -> ...)`: change the TypeScript tree or the Java types by code. Only for what the words above cannot say.
- `patch/overrides.d.ts`: whole declarations, in TypeScript, that take the place of the library's own ones with the same name.
