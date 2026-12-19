### mapped-type: an object type made from another

TypeScript:

```ts
interface Names { a: string; b: string }
interface Table<T> { columns: { [K in keyof T]: string } }
```

The keys are those of `T`, so it became a dictionary, `JSRecord<JSString>`. That is usually right, because the names are only known to the caller:

```java
p.member("Table.columns").accept("the keys are the caller's own column names, so a dictionary of strings is the honest type");
```

Result:

```text
Table: JSRecord<JSString> columns();
```
