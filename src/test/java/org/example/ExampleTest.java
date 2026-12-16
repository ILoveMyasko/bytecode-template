package org.example;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ExampleTest {
    private static final String SAMPLE = "src/main/resources/sample.jar";

    @TempDir
    Path tempDir;

    @Test
    void writesSampleReport() throws IOException {
        Path output = tempDir.resolve("reports/sample.json");
        Example.run(new String[]{SAMPLE, output.toString()});

        JsonNode report = new ObjectMapper().readTree(output.toFile());
        assertEquals(8, report.get("classCount").asInt());
        assertEquals(8, report.get("classes").size());
        assertEquals(1, report.get("maxInheritanceDepth").asInt());
        assertEquals(0.625, report.get("averageInheritanceDepth").asDouble());
        assertEquals(0.75, report.get("averageOverriddenMethods").asDouble());
        assertEquals(0.875, report.get("averageFields").asDouble());

        JsonNode abc = report.get("abc");
        assertEquals(6, abc.get("assignments").asInt());
        assertEquals(35, abc.get("branches").asInt());
        assertEquals(7, abc.get("conditions").asInt());
        assertEquals(Math.sqrt(6 * 6 + 35 * 35 + 7 * 7), abc.get("value").asDouble());
        JsonNode first = report.get("classes").get(0);
        assertEquals("AKt", first.get("name").asText());
        assertEquals(20, first.get("abc").get("branches").asInt());
    }

    @Test
    void rejectsMissingArgumentsAndBadInput() throws IOException {
        assertThrows(IllegalArgumentException.class, () -> Example.run(new String[]{}));
        Path input = tempDir.resolve("broken.jar");
        assertThrows(IOException.class, () -> Example.run(new String[]{input.toString()}));
        Files.writeString(input, "bad archive");
        assertThrows(IOException.class, () -> Example.run(new String[]{input.toString()}));
    }

    @Test
    void rejectsInvalidOutputAndProtectsInput() {
        assertThrows(IOException.class, () -> Example.run(new String[]{SAMPLE, tempDir.toString()}));
        assertThrows(IOException.class, () -> Example.run(new String[]{SAMPLE, SAMPLE}));
    }
}
