# How TypeScript becomes Java

What ts2jso writes for each form of TypeScript declaration, for TeaVM's JavaScript backend; its WebAssembly GC backend takes the same files. Every example on this page is run by ts2jso's own tests: the Java lines shown are lines of the generated files.

Four rules lie behind all of it:

- **Give Java the exact type where JavaScript can keep the promise, and a plain `JSObject` where it cannot.** A type that looks right and is wrong at run time is worse than none.
- **Absent is `null`.** JavaScript has `undefined` and `null`; TeaVM passes `undefined` to Java as something that is neither `null` nor usable. Every member that may be missing goes through a small helper that turns it into `null`.
- **Nothing is dropped silently.** Each declaration gets a line in `report.jsonl`: generated, simplified or skipped, with the reason.
- **The same input gives the same output**, byte for byte. Names come from the declarations, never from a counter that another change could shift.

The helpers (`Js`, `Is`, `JSRecord`, `JSIterable` and a few more) are one small library, `teavmfans-ts2jso-runtime`, which every binding depends on.

## Interfaces

```ts
interface Door {
  readonly id: string;
  open: boolean;
  label?: string;
  knock(times: number, name?: string): void;
}
```

```java
public interface Door extends JSObject {
    @JSProperty("id") String id();
    @JSProperty("open") boolean open();
    @JSProperty("open") void open(boolean value);
    default String label() { return Js.str(Js.get(this, "label")); }
    void knock(double times);
    void knock(double times, String name);
```

A property is a method of the same name to read it, and one with a parameter to write it. `label` may be absent, so it goes through the helper and answers `null`. An optional parameter gives a second, shorter method. TypeScript has only `number`, which is `double`; a [patch](../README.md#a-patch-for-what-the-rules-cannot-know) can say `int` for one member or, for a library that counts and never measures, for all of them.

## Objects the caller makes

```ts
interface FetchOptions {
  method?: string;
  timeout?: number;
  "keep-alive"?: boolean;
}
```

```java
    static FetchOptions create() { return JSObjects.create(); }
    default FetchOptions method(String value) { Js.set(this, "method", Js.of(value)); return this; }
    default Double timeout() { return Js.num(Js.get(this, "timeout")); }
    default FetchOptions keep_alive(boolean value) { Js.set(this, "keep-alive", Js.of(value)); return this; }
```

A type made only of properties is usually an options object, so it gets `create()` and writers that chain: `FetchOptions.create().method("POST").timeout(5)`. An absent number or boolean is `null`, so it is read as `Double` or `Boolean`.

## Classes

```ts
interface Reply { ok: boolean }
declare var Reply: {
  prototype: Reply;
  new (body?: string): Reply;
  error(): Reply;
};
declare class Upload extends Reply { constructor(body: string); cancel(): void }
```

```java
@JSClass
public class Reply implements JSObject {
    public Reply() {}
    public Reply(String body) {}
    public static native Reply error();
public class Upload extends Reply {
    public Upload(String body) {}
    public native void cancel();
```

Both ways of declaring a class work: `declare class`, and the pair of an interface and a variable that browsers' declarations use. Only these types can be tested with `instanceof`. Some libraries declare a class that does not exist under that name at run time; `ts2jso learn` asks the real runtime and takes the test away for those.

## Unions

```ts
type Id = string | number;
interface Table { find(id: Id): Id; key: Id | null }
```

```java
public sealed interface Id extends JSUnion {
    record Str(String value) implements Id { @Override public JSObject toJs() { return Js.of(value); } }
    record Num(double value) implements Id { @Override public JSObject toJs() { return Js.of(value); } }
        if (Is.string(js)) return new Str(Js.str(js));
    default Id find(String id) { return Id.from(Js.call(this, "find", Js.of(id))); }
    default Id find(double id) { return Id.from(Js.call(this, "find", Js.of(id))); }
    default Id key() { return Id.from(Js.get(this, "key")); }
```

Going in, a small union is one overload per member, so nothing needs wrapping. Coming out, it is a sealed type with a record per member, and Java's `switch` takes it apart:

```text
switch (table.key()) {
    case Id.Str s -> ...s.value()
    case Id.Num n -> ...n.value()
}
```

Objects are told apart by the property whose fixed value differs in each of them. The generator finds it in the declarations:

```ts
interface Circle { shape: "circle"; radius: number }
interface Square { shape: "square"; side: number }
interface Canvas { last(): Circle | Square }
```

```java
public sealed interface CircleOrSquare extends JSUnion {
        if (Is.tagged(js, "shape", "circle")) return new OfCircle((Circle) js);
    default CircleOrSquare last() { return CircleOrSquare.from(Js.call(this, "last")); }
```

The tests there are: `typeof` for strings, numbers, booleans and functions; `instanceof` for classes; `Array.isArray`; the fixed property; and whether a value can be iterated. One member may be left without a test: it is what remains when the others are ruled out. When two members have none, the type is `JSObject` and the report says `union-no-test`:

```ts
interface Head { offset: number }
interface Tail { suffix: number }
interface Reader { range(): Head | Tail }
```

```java
    JSObject range();
```

A parameter with more than six combinations takes the union type itself, with `of(...)` to make one, and keeps its plain string or number form beside it. A union inside a type argument (`Promise<string | File>`) stays `JSPromise<JSObject>`; the caller applies `FileOrString.from` to the value.

## Fixed strings

```ts
type Region = "eu" | "us-east";
interface Place { region?: Region }
```

```java
public final class Region {
        EU = "eu",
        US_EAST = "us-east";
    default String region() { return Js.str(Js.get(this, "region")); }
```

A Java enum would need converting at every call, so the values are constants and the type is `String`.

Overloads that differ only in a fixed string are one JavaScript method that answers differently. Java cannot tell them apart by type, so each becomes a method of its own:

```ts
interface Store {
  get(key: string, type: "text"): Promise<string>;
  get(key: string, type: "bytes"): Promise<ArrayBuffer>;
}
```

```java
    default JSPromise<JSString> getText(String key) { return Js.call(this, "get", Js.of(key), Js.of("text")); }
    default JSPromise<ArrayBuffer> getBytes(String key) { return Js.call(this, "get", Js.of(key), Js.of("bytes")); }
```

## Functions

```ts
interface Events {
  on(name: string, listener: (event: Date) => void): void;
}
type Handler = (url: string) => string | Promise<string>;
```

```java
    void on(String name, EventsOnListener listener);
public interface EventsOnListener extends JSObject {
    void call(JSDate event);
public interface Handler extends JSObject {
    JSPromise<JSString> call(String url);
```

Each function type becomes an interface with one method, so a lambda fits: `events.on("tick", e -> ...)`. A handler that may answer at once or with a promise always answers with the promise in Java.

An argument that the caller leaves out is `null` in the lambda. TeaVM alone would hand over JavaScript's `undefined`, which passes a `!= null` test, so these callbacks go through a small wrapper:

```ts
type Command = (state: Date, dispatch?: (change: string) => void) => boolean;
interface Keys { bind(key: string, command: Command): void }
```

```java
    boolean call(JSDate state, CommandDispatch dispatch);
    static JSFunction js(Command f) { return Functions.of(f); }
    default void bind(String key, Command command) { Js.call(this, "bind", Js.of(key), Functions.of(command)); }
```

`Command.js(lambda)` makes the JavaScript function by hand, for the places that take any function: a dictionary of them, or `JSFunction` itself. A function that came from JavaScript goes back as it is. A number, a boolean or a union that may be missing stays a `JSObject` inside a callback, because TeaVM hands it over unconverted: use `Js.num(x)`, `Js.bool(x)` or the union's `from(x)`.

A constant whose type is a declared function type can be called, and it can be handed on as a value:

```ts
type Action = (state: Date, dispatch?: (change: string) => void) => boolean;
declare const undo: Action;
declare function chain(...actions: Action[]): Action;
```

```java
    @JSTopLevel public static native boolean undo(JSDate state, ActionDispatch dispatch);
    @JSTopLevel @JSProperty("undo") public static native Action undo();
    public static Action chain(Action... actions) { return Js.orNull(chain$(Js.each(actions, f -> Functions.of(f)))); }
```

So `chain(undo(), (state, dispatch) -> ...)` mixes the library's functions and your own.

## Type arguments

```ts
interface Page<T, M = string> { items: T[]; note: M; later(): Promise<string> }
interface Wait { until(work: Promise<any>): void }
```

```java
public interface Page<T extends JSObject> extends JSObject {
    @JSProperty("items") JSArray<T> items();
    @JSProperty("note") String note();
    JSPromise<JSString> later();
    void until(JSPromise<?> work);
```

Inside a type argument, text and numbers are `JSString` and `JSNumber`; TeaVM does not convert them there. Java has no defaults for type parameters, so a parameter that has one is replaced by it; a patch can keep it.

## Namespaces and modules

```ts
declare namespace Shapes { class Box { constructor(size: number) } function largest(): Box }
declare module "acme:mail" { export function send(to: string): Promise<void> }
```

```java
@JSClass(name = "Shapes.Box")
    public static native Box largest();
@JSModule("acme:mail")
public abstract class AcmeMail implements JSObject {
    @JSTopLevel public static native JSPromise<JSUndefined> send(String to);
```

A namespace or module becomes a Java package for its types, and a class for its functions and variables. Global functions are in `Globals`, meant for `import static`.

## Packages that import each other

The declarations of an ordinary npm package are one module. Its name is not repeated in Java: the types are in the binding's own Java package, its functions in one class called after it, and a default export keeps the name it has inside.

```ts my-model
import { Extra } from "somewhere-else";
declare class Node { readonly size: number; readonly extra: Extra; static from(dom: Element): Node }
declare class Cache { clear(): void }
declare function join(a: Node, b: Node): Cache;
export { Node, join };
```

```java
@JSModule("my-model")
public class Node implements JSObject {
    @JSProperty("extra") public native JSObject extra();
    public static native Node from(Element dom);
public abstract class MyModel implements JSObject {
    @JSTopLevel public static native Cache join(Node a, Node b);
@JSClass(transparent = true)
public abstract class Cache implements JSObject {
```

A type imported from a package that has a binding of its own, in a folder beside this one, is that binding's Java type, and the Maven artifact depends on that artifact. Without one it is a `JSObject`, and the report says `unresolved:somewhere-else#Extra`. A class the package uses and does not export can be neither made nor tested with `instanceof` (`not-exported`).

Packages that import each other in a circle share one artifact, each with its own Java package, because Maven knows no circles: `[[together]]` in `binding.toml`.

## A package in several files

Many packages, above all those written in JavaScript with types made from it, have one `.d.ts` file for each source file. ts2jso reads them from the main file on and joins them into one before anything else happens: what the main file hands out, and whatever that needs, however many files pass it on. The rest of this page then holds as it stands.

- Everything that is used is there; a declaration that nothing reachable needs is left out.
- A name that two files use for different things keeps it once and gets a number the second time, `Options$1`. The same when a package has a class `Text` and somewhere means the browser's `Text`.
- `export * as tools from "./tools.js"` becomes a namespace, `Tools`.

A class can be built on one of another package that has no binding. Without it, its methods would be missing: `Doc` in `yjs` has `on` and `off` from `lib0`. `inline = ["lib0/observable"]` in `binding.toml` takes that module's declarations in.

## Events told apart by a string

```typescript
on<Name extends keyof DocEvents>(name: Name, listener: DocEvents[Name]): void
```

Java has no type that depends on the value of a string, so the general method takes any object. One line in a patch, `p.type("Doc").events("DocEvents", "on", "off")`, adds a method for each event, whose lambda has the right parameters: `doc.onUpdate((update, origin, doc, transaction) -> ...)`. `offUpdate` takes the same listener away again.

## The browser's types

`Element`, `Document`, `KeyboardEvent` and the rest are TeaVM's own wrappers from `teavm-jso-apis`. Where TeaVM has no wrapper yet, the nearest one is used and the report says `nearest-lib-type`: a `ClipboardEvent` is an `Event`. A package may have a `Node` of its own beside the browser's; the two are never mixed up.

Nodes are told apart by `nodeType`, not by `instanceof`, so it also works on a server, where the browser's classes do not exist:

```ts
type Spec = Element | { dom: Element } | string;
```

```java
    record OfElement(Element value) implements Spec { @Override public JSObject toJs() { return Js.of(value); } }
    record OfSpecDom(SpecDom value) implements Spec { @Override public JSObject toJs() { return Js.of(value); } }
        if (Is.element(js)) return new OfElement((Element) js);
```

## Names

- A name that Java does not allow gets an underscore (`default_`, `_0`, `keep_alive`); a method that would clash with a final one of `Object` too (`wait_`). The real name is in the annotation or the helper call.
- A type without a name is called after the place where it stands: `EventsOnListener` is the `listener` of `on` in `Events`. In a declared union it is called after the union and a property only it has: `SpecDom`.
- A member that clashes with an inherited one of another type gets an underscore and the remark `renamed` in the report.

## Standard types

TypeScript's own types map to what TeaVM has (`Promise` to `JSPromise`, `Date` to `JSDate`, `Uint8Array` to `Uint8Array`) or to the runtime library (`Record<string, T>` to `JSRecord<T>`, `Iterable<T>` to `JSIterable<T>`, whose `list()` gives a Java list for a `for` loop). The table is a [text file](../src/main/resources/teavmfans/ts2jso/lib-types.txt).

## What is simplified, and the words the report uses

- `conditional-type`, `mapped-type`, `indexed-access`, `intersection-part`, `too-deep`: types that TypeScript computes. They are evaluated where the answer does not depend on a type parameter, and are `JSObject` or a dictionary otherwise.
- `union-no-test`, `union-in-type-argument`, `union-in-callback`, `undefined-in-callback`, `parameter-widened`: see above.
- `function-in-type-argument`: a function inside a dictionary or a list, which is `JSFunction` there; `.js(lambda)` makes one.
- `not-exported`, `nearest-lib-type`: see above.
- `class-value`: `typeof SomeClass` as a value, which is `JSFunction`.
- `null-parameter`: a number or boolean that may also be `null`; Java's parameter takes the number only.
- `handler-object`: where a function or an object with a `handleEvent` method is accepted, only the function form is offered, so that a lambda is not ambiguous.
- `rest-in-callback`: the extra arguments of a callback are left out.
- `overload-merged`: overloads whose Java form would be the same; the first one counts.
- `unresolved:Name`: a type from a package without a binding, or one of the browser's that TeaVM has nothing like.
- `symbol-member`, `protected`, `private`, `never`, `absent-at-runtime`: left out.
