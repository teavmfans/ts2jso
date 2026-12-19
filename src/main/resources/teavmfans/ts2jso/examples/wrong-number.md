### A number that is always whole

TypeScript:

```ts
interface Answer { status: number }
```

TypeScript has only `number`, so this is a `double`, and printing it gives `404.0`. A status code is always whole:

```java
p.member("Answer.status").asInt();
```

Result:

```text
Answer: @JSProperty("status") int status();
```
