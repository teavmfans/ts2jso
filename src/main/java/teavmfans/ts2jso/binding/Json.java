package teavmfans.ts2jso.binding;

import module java.base;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.util.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.dataformat.toml.TomlMapper;

/** Reading and writing of the tool's own files; written text is the same on every machine. */
public final class Json {
    private Json() {}

    static final JsonMapper MAPPER = JsonMapper.builder().serializationInclusion(JsonInclude.Include.NON_EMPTY).configure(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY, false)
            .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true).build();
    static final TomlMapper TOML = TomlMapper.builder().build();

    public static String line(Object o) { return write(MAPPER.writer(), o); }

    public static String pretty(Object o) {
        var indent = new DefaultIndenter("  ", "\n");
        return write(MAPPER.writer(new DefaultPrettyPrinter().withObjectIndenter(indent).withArrayIndenter(indent)), o) + "\n";
    }

    static String write(ObjectWriter w, Object o) {
        try { return w.writeValueAsString(o); } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    public static <T> T read(Path file, Class<T> type) throws IOException { return (file.toString().endsWith(".toml") ? TOML : MAPPER).readValue(Files.readString(file), type); }
    public static JsonNode tree(String json) throws IOException { return MAPPER.readTree(json); }
}
