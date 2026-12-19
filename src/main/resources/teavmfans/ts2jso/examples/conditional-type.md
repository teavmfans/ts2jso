### conditional-type: a type computed by TypeScript

TypeScript:

```ts
interface Job<T> { result: T extends string ? string : number }
```

Which branch holds depends on `T`, which Java cannot follow, so the property is a plain `JSObject`. When both answers are known, say them as a union; the caller gets a sealed type:

```java
p.member("Job.result").type("string | number");
```

Result:

```text
Job: default NumberOrString result() { return NumberOrString.from(Js.get(this, "result")); }
```
