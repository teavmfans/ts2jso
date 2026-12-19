### indexed-access: the type of another type's member

TypeScript:

```ts
interface Events { open: { at: number }; close: { code: number } }
interface Hub { last<K extends keyof Events>(name: K): Events[K] }
```

The answer depends on the string passed in, so it became `JSObject`. When the possible answers share no test, keep it and say so; when one answer is meant, name it:

```java
p.member("Hub.last").type("(name: string) => { at?: number; code?: number }");
```

Result:

```text
Hub: HubLast last(String name);
HubLast: default Double code() { return Js.num(Js.get(this, "code")); }
```
