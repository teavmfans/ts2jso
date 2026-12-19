package teavmfans.ts2jso;

import module java.base;
import org.junit.jupiter.api.*;
import teavmfans.ts2jso.map.Gen;

import static org.junit.jupiter.api.Assertions.*;

/** docs/mapping.md promises that its examples are real: each Java line shown must be a line of what its TypeScript generates. */
class DocsTest {
    @TestFactory Stream<DynamicTest> examplesOfTheMappingPage() throws IOException {
        var m = Pattern.compile("```ts ?([\\w-]*)\n(.*?)```\\s+```java\n(.*?)```", Pattern.DOTALL).matcher(Files.readString(Path.of("docs/mapping.md")).replace("\r\n", "\n"));
        var tests = new ArrayList<DynamicTest>();
        while (m.find()) {
            String npm = m.group(1), ts = m.group(2), java = m.group(3);
            tests.add(DynamicTest.dynamicTest(ts.lines().findFirst().orElse("?"), () -> {
                var all = String.join("\n", (npm.isEmpty() ? new Gen(ts, p -> {}) : Gen.packages(npm, ts)).java.values());
                var lines = all.lines().map(String::strip).collect(Collectors.toSet());
                for (var l : java.lines().map(String::strip).filter(s -> !s.isEmpty()).toList()) assertTrue(lines.stream().anyMatch(x -> x.equals(l) || x.equals(l + " {") || x.startsWith(l + " ")), () -> "not generated: " + l + "\nin:\n" + all);
            }));
        }
        assertTrue(tests.size() >= 10, "examples found: " + tests.size());
        return tests.stream();
    }
}
