# ts2jso

**Java bindings for TeaVM, generated from TypeScript declaration files.**

[TeaVM](https://teavm.org) compiles Java to JavaScript and WebAssembly. Java code reaches JavaScript through [JSO](https://teavm.org/docs/runtime/jso.html) interfaces, and those are written by hand: TeaVM's own `jso-apis` module is 269 hand-written files, and every library outside it means writing more. Almost every JavaScript library already describes its API in a `.d.ts` file. ts2jso reads those files and writes the Java, the way `jextract` writes Java bindings from C headers.

Status, December 2026: it works for Cloudflare Workers, for ProseMirror, the rich-text editor toolkit, and for Yjs, which lets several people edit one document, and a Cloudflare Worker written in Java on the result is in production. The bindings are in [teavmfans/bindings](https://github.com/teavmfans/bindings), on Maven Central: Cloudflare Workers as a release, the others as snapshots for now.

## What the first three libraries show

**Cloudflare Workers.** `@cloudflare/workers-types` is 18,586 lines of declarations: classes, options objects, unions, overloads, streams, crypto, WebSockets, SQL, modules and a good deal of type arithmetic.

- 7,641 declarations and members: 7,020 generated as declared, 583 simplified, 38 left out, each with its reason in the report.
- 1,656 Java files. `javac` compiles them at Java 21, and TeaVM accepts every one of their 12,500 methods.
- In Cloudflare's own runtime, `workerd`, all 340 classes, functions and methods the binding names exist, and Java tests run inside a SQLite-backed Durable Object.
- Two runs give byte-identical output.
- A real worker with three Durable Objects, Google sign-in, sealed tokens, quotas in SQL, hibernating WebSockets and alarms, 1,645 lines of TypeScript, was rewritten in Java on this binding alone. It passes the same 35 contract tests as the original, gives the same answers to 269 ordinary and odd requests, and carries on with the storage the original left. It is larger (70 KB compressed against 16 KB), uses about the same CPU time, and needs no JavaScript written by hand.

**ProseMirror**, an ordinary npm library in eleven packages that import each other, 4,843 lines of declarations. With them an editor can be written in Java: documents, the editor on the page, commands, key bindings, undo, input rules, lists.

- 1,097 declarations and members: 1,022 generated as declared, 57 simplified, 18 left out, all of them private.
- All 360 names exist in the real packages, and 60 Java tests run against them: building documents, changing them, plugins with their own state, HTML in and out, commands of the library and of Java in one chain, and an editor on a page (happy-dom) whose nodes are drawn by Java.
- The patches for it are short: whole numbers are `int`, three types keep their type parameter, and six declarations get a better type. Eight of the eleven packages needed nothing else.
- A [whole editor](https://github.com/teavmfans/bindings/tree/main/examples/prosemirror-editor), with a toolbar, keys, undo and lists, is 120 lines of Java and 40 KB of JavaScript beside ProseMirror itself.

**Yjs**, a library written in JavaScript whose types are spread over 42 files that import each other, 3,600 lines.

- 829 declarations and members: 744 generated as declared, 78 simplified, 7 left out.
- All 368 names exist in the real library, and 17 Java tests run against it: text, lists, maps and XML that several documents edit apart and that end up the same, undo of one's own changes only, observers, and positions that stay with their text.
- The class its documents are built on comes from another package; one line takes it in.

**JavaScript or WebAssembly.** The same bindings work with both of TeaVM's web backends. Its WebAssembly GC backend accepts every generated method of all twelve bindings, Cloudflare's 12,500 among them, and the Java tests of Yjs and of ProseMirror, 72 in all, pass there as they do in JavaScript. The one exception is named under [Known gap](#known-gap).

## What you get

```java
var answer = fetch("https://example.com/items", RequestInit.create()
        .method("POST")
        .headers(JSRecord.of("content-type", "application/json"))
        .body("{\"n\": 5}")).await();

for (var row : state.storage().sql().<Item>exec("SELECT * FROM items WHERE size > ?", of(10)).list())
    total += row.size();

switch (form.get("photo")) {
    case FileOrString.OfFile f -> save(f.value().name(), f.value().size());
    case FileOrString.Str s -> note(s.value());
    case null -> {}
}
```

Options objects are made and chained, text is `String`, what may be absent is `null`, and a union is a sealed type that `switch` takes apart. [How each TypeScript form becomes Java](docs/mapping.md) goes through all of it.

## How it works

![The ts2jso pipeline: parse, lower, map, compile check, with a report](docs/img/pipeline.svg)

*`.d.ts` files are parsed into a syntax tree that keeps every construct, by a parser written in Java: no Node.js and no TypeScript compiler. Names are resolved and TypeScript's computed types evaluated as far as they can be. The result is mapped to Java, compiled, and tried in the real runtime. Anything simplified or left out is written to a report, never dropped silently.*

The shape is borrowed from [ScalablyTyped](https://scalablytyped.org/docs/encoding), which converts the whole of DefinitelyTyped for Scala.js.

## A binding project

`ts2jso init <npm package>` starts one. It is a folder that holds what is specific to that package, and nothing else:

```text
binding.toml          the npm package, its exact version, the Java package, where the tests run (workerd or bun)
binding.lock.json     npm's hash of the input, the digest of the output, the score, the releases
patch/                what the general rules cannot know about this library
src/main/java/        Java written by hand that ships beside the generated code, if any
src/test/java/        tests, run by TeaVM in the real runtime
report.jsonl          one line per declaration: generated, simplified or skipped, and why
api.txt               one line per Java signature, so that a change shows as a small diff
```

The generated Java is not kept in the repository. It is made again from the lock file, and ships in the sources jar.

```sh
ts2jso learn <folder>     # ask the real runtime which declared names exist
ts2jso check <folder>     # generate, compile, run; says GOOD or what is wrong
ts2jso version <folder>   # the Maven version: <npm version>-<revision>
```

`check` is the one command that says whether a binding is good: the generation runs and repeats itself exactly, `javac` and TeaVM accept all of it, every name exists in the real runtime, the tests pass, and the score is not worse than last time. With `webassembly = true` in `binding.toml` the tests run a second time as WebAssembly.

A package that imports another one's types uses the binding of that package, from the folder beside it. The run makes the neighbour again and compares: the names must be exactly those the neighbour's own check passed. Packages that import each other in a circle share one artifact.

## A patch, for what the rules cannot know

A patch is a Java class that ts2jso compiles and runs itself. It names declarations by the ids of the report:

```java
public final class Patch implements LibraryPatch {
    public void apply(Patcher p) {
        p.member("Response.status").asInt();
        p.type("DigestStream").runtimeName("crypto.DigestStream");
        p.member("(globals).queueMicrotask").type("(task: () => void) => void");
    }
}
```

The patch is applied on every run, so a correction is made once. A line that matches nothing stops the run, so a patch cannot quietly go out of date when the library changes.

## The AI step

Most of what the generator cannot settle is a small decision that needs reading the library's documentation: two overloads that need two names, a type from outside the package. `ts2jso curate` writes these as a task for a coding agent, in three parts: the goal with the list of open items, worked examples for each kind of problem, and the numbers that count as success. The agent writes patch lines and tests. `ts2jso curate --verify` then runs the check independently and accepts the result or sends it back with what is missing.

For `@cloudflare/workers-types` 14 declarations of 7,642 were left for this step. An agent that was given the prompt file and nothing else settled them in one round.

When nothing is open the step is skipped. It never edits generated code, so whatever an agent does stays repeatable and can be read in the patch.

## Versions

A binding has the version of its npm package and a revision: `5.20261007.1-1`. The revision goes up when the content changes, because of a new generator or a changed patch, and stays when it does not. A published version is never overwritten, and bindings for several versions of a library can exist side by side.

## Design principles

These come from the projects that did this before for other languages, and from what happened to them.

1. **Map the common shapes, report the rest.** No converter has translated the full TypeScript type system into a nominal language. The ones still in use map what they can, fall back to a raw JavaScript object for the rest, and say exactly what they simplified. Kotlin's official converter, Dukat, never handled union types and is now deprecated.
2. **Keep generated code and curated code apart.** Every ecosystem that lasted ended up with a generated layer that is rewritten on each new version and a curated layer that is never overwritten.
3. **Believe the runtime, not the declarations.** Declarations are written for a type checker and are wrong about the runtime in small ways. Every name is asked for where it has to exist.
4. **Pure Java.** ts2jso runs anywhere Java runs.

![Generated and curated layers](docs/img/layers.svg)

*Application code uses the curated layer, which overlays the generated one. Generating again for a new version of the library rewrites only the generated layer.*

## Install

ts2jso needs a JDK 25 or newer, not only a JRE: it compiles Java itself.

- Windows: `curl.exe -fLo ts2jso.exe https://github.com/teavmfans/ts2jso/releases/latest/download/ts2jso.exe`, then `.\ts2jso.exe install`. It puts itself on your PATH, fetches its jar on the first run and updates itself with `ts2jso update`.
- Any system: download `ts2jso.jar` from the [latest release](https://github.com/teavmfans/ts2jso/releases/latest) and run `java -jar ts2jso.jar`.

## Build it

Requires JDK 25 and Maven.

```sh
cd runtime && mvn install && cd ..
mvn install
dev/ts2jso --help
```

`ts2jso parse` reads any `.d.ts` file or folder and reports what it found. The parser reads 2,394 real-world files (1.17 million lines, TypeScript's own `lib.*.d.ts` among them) without an error.

## Known gap

- In TeaVM's WebAssembly backend, a function that came from JavaScript cannot be given back to it: ProseMirror's `chainCommands(deleteSelection(), ...)` fails there. The fault is in TeaVM's loader; with the JavaScript backend it works.

## Prior art

ts2jso stands on what these projects learned. None of them targets TeaVM.

- **Scala.js:** [ScalablyTyped](https://github.com/ScalablyTyped/Converter), the model for ts2jso: its own TypeScript parser on the JVM, all of DefinitelyTyped, and the [documented way](https://www.scala-js.org/doc/tutorial/scalablytyped.html) to use JavaScript libraries from Scala.js.
- **Kotlin/JS:** [Dukat](https://github.com/Kotlin/dukat), JetBrains' converter, now deprecated; [kotlin-wrappers](https://github.com/JetBrains/kotlin-wrappers), generated with [Karakum](https://github.com/karakum-team/karakum) plus hand-written declarations.
- **F#:** ts2fable, then [Glutinum](https://fable.io/blog/2024/2024-01-01-Glutinum_a_new_era.html); the discussion "[Stop using auto-generated files](https://github.com/fable-compiler/fable-import/issues/75)".
- **OCaml and ReScript:** [ts2ocaml](https://github.com/ocsigen/ts2ocaml). **Haxe:** [dts2hx](https://github.com/haxiomic/dts2hx). **Java:** [JSweet](https://github.com/cincheo/jsweet)'s candies, the closest Java precedent.
- **Rust and Dart** generate their web bindings from WebIDL rather than `.d.ts`: [web-sys](https://rustwasm.github.io/docs/wasm-bindgen/) and [package:web](https://pub.dev/packages/web). For `.d.ts`, Rust has [ts-gen](https://github.com/littledivy/ts-gen).
- **TeaVM itself:** issue [#802](https://github.com/konsoletyper/teavm/issues/802) lists JavaScript API wrappers as missing work; each request for a single missing wrapper (Web Share, WebGPU, more) is a gap a generator closes.

## Roadmap

1. A release of the ProseMirror and Yjs bindings.
2. Breadth: popular packages, with a published list of how much of each generates.
3. A large repository of bindings, one artifact per npm package. The measure of success: every JavaScript library that Scala.js and Kotlin/JS can use, available to Java, produced automatically.

## Licence

Apache-2.0.
