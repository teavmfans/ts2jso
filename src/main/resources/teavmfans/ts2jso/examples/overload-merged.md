### overload-merged: overloads that Java cannot tell apart

TypeScript:

```ts
interface Options<T> { type: T }
interface Store {
  get(key: string, options: Options<"text">): Promise<string>;
  get(key: string, options: Options<"bytes">): Promise<ArrayBuffer>;
}
```

Both become `get(String, Options)`, so only the first survives and `ArrayBuffer` is lost. Give the other one a name of its own:

```java
p.member("Store.get(string, Options<\"bytes\">)").javaName("getBytes");
```

Result:

```text
Store: JSPromise<JSString> get(String key, Options<JSString> options);
Store: @JSMethod("get") JSPromise<ArrayBuffer> getBytes(String key, Options<JSString> options);
```
