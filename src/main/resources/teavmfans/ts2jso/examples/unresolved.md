### unresolved: a type from outside the package

TypeScript:

```ts
interface Server { listen(port: number, on: NodeSocket): void }
```

`NodeSocket` is declared nowhere in the package, so the parameter is a plain `JSObject`. Declare the part of it that is needed in `patch/overrides.d.ts`, or give the member a type that exists:

```java
p.member("Server.listen").type("(port: number, on: { write(s: string): void }) => void");
```

Result:

```text
Server: void listen(double port, ServerListenOn on);
ServerListenOn: void write(String s);
```
