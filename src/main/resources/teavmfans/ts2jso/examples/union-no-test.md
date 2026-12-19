### union-no-test: a union whose members cannot be told apart

TypeScript:

```ts
interface Head { kind: string; bytes: number }
interface Tail { kind: string; last: boolean }
type Range = Head | Tail;
interface Reader { range: Range }
```

`kind` is declared as any string, so the generator cannot use it. When the documentation names the values, correct the declaration in `patch/overrides.d.ts`. Otherwise `JSObject` is right and the caller decides:

```java
p.type("Range").accept("both are plain objects without a tag; the caller knows which one was asked for");
```

Result:

```text
Reader: @JSProperty("range") JSObject range();
```
