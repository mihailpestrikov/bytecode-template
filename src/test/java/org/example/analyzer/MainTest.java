package org.example.analyzer;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MainTest {

    private static final String SAMPLE_JAR = "src/main/resources/sample.jar";

    @TempDir
    Path dir;

    @Test
    void writesJsonReport() throws IOException {
        Path output = dir.resolve("reports/sample.json");

        assertEquals(0, Main.run(SAMPLE_JAR, output.toString()));

        JsonObject json = JsonParser.parseString(Files.readString(output)).getAsJsonObject();
        assertEquals(8, json.getAsJsonObject("summary").get("classCount").getAsInt());
        assertEquals(8, json.getAsJsonArray("classes").size());
    }

    @Test
    void failsOnWrongArguments() {
        assertEquals(2, Main.run());
        assertEquals(2, Main.run(SAMPLE_JAR, "report.json", "extra"));
    }

    @Test
    void failsOnMissingJar() {
        assertEquals(1, Main.run(dir.resolve("missing.jar").toString(), dir.resolve("report.json").toString()));
    }

    @Test
    void failsWhenOutputIsDirectory() {
        assertEquals(1, Main.run(SAMPLE_JAR, dir.toString()));
    }
}
