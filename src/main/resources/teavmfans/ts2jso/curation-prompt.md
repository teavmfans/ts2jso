# Curate the TeaVM binding of @npm@

## 1. Goal and instructions

`ts2jso` made Java bindings (TeaVM JSO) from the TypeScript declarations of this npm package. @count@ declarations are open: the generator gave them a weaker or stranger Java form than a person would. Settle each one by writing lines of a patch, which the generator applies on every run, so the result can be repeated.

- Work in `@dir@`.
- Change only `patch/` (the patch and, if needed, `overrides.d.ts`), `src/main/java/` (Java that ships beside the generated code) and `src/test/java/` (tests).
- Never edit `target/`, `report.jsonl`, `api.txt`, `binding.lock.json`, `pom.xml` or `patch/absent.txt`: the tool writes them. Never edit `binding.toml`.
- For each item choose one: a patch line that gives it a better form, or `accept("why")` when the present form is right for this library. The reason in `accept` must be true of this declaration, not a formula.
- Read the declaration and its comment in the library's `.d.ts` before deciding, and look at the generated Java in `target/generated-sources/ts2jso/`.
- Prefer the smallest change. Do not rename what is not listed here.

### Open items

@items@

### The patch language

@reference@

## 2. Reference examples

Each case shows the TypeScript, what went wrong, the patch line and the Java that came out. They are run by ts2jso's own tests.

@examples@

## 3. Success criteria

Run this as often as you need; it prints one line per step and exits 0 only when all is good:

```text
ts2jso check @dir@
```

- Score now: @score@.
- The check must end with GOOD, and its score line must say `open items: 0`.
- The score may not get worse.
- Passing tests: @testsBefore@ now, at least @testsWanted@ wanted. Add one test for each kind of item, which calls the changed Java in the real runtime and would fail without your patch line. A test is a `public static void` method without parameters (or with the Durable Object state as its only one) in a class whose name ends with `Test`; it may call `await()` on a promise and fails by throwing. When the runtime has no instance of a type (a storage binding, a service), make a stand-in with `@JSBody(script = "return { ... };")` that answers with what it was given; that still proves the name and the arguments your patch line produces.

When you are done, stop. The result is judged by `ts2jso curate --verify`, which runs the same check independently; what it finds missing is added below.
