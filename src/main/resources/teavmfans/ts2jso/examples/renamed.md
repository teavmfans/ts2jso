### renamed: a member that clashes with an inherited one

TypeScript:

```ts
interface Plan { size?: number | bigint }
declare class Fixed implements Plan { constructor(); get size(): number }
```

`Plan.size()` returns the union and `Fixed.size()` a `double`; Java does not allow both, so the second was called `size_`. A name that says what it is reads better:

```java
p.member("Fixed.size").javaName("fixedSize");
```

Result:

```text
Fixed: @JSProperty("size") public native double fixedSize();
```
