package net.ena.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class EnaConfigTest {
    @TempDir
    Path directory;

    @Test
    void missingFileCreatesEnabledDefaults() throws Exception {
        Path path = directory.resolve("ena.json");
        assertTrue(EnaConfig.load(path));
        assertTrue(EnaConfig.get().enabled);
        assertTrue(EnaConfig.get().horseFireProtection);
        assertFalse(EnaConfig.get().wolfFireProtection);
        assertTrue(Files.readString(path).contains("\"wolfFireProtection\": false"));
        assertTrue(Files.readString(path).contains("//"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{broken", "", "null", "[]", "{\"enabled\":null}",
            "{\"useLuckPerms\":\"false\"}", "{} /* unclosed", "{\"enabled\":tr/*note*/ue}"})
    void rejectedReloadPreservesPermissionsAndFile(String invalid) throws Exception {
        Path path = directory.resolve("ena.json");
        Files.writeString(path, "{\"enabled\":false,\"useLuckPerms\":true}");
        assertTrue(EnaConfig.load(path));
        EnaConfig previous = EnaConfig.get();
        Files.writeString(path, invalid);
        assertFalse(EnaConfig.load(path));
        assertSame(previous, EnaConfig.get());
        assertTrue(EnaConfig.get().useLuckPerms);
        assertFalse(EnaConfig.get().enabled);
        assertEquals(invalid, Files.readString(path));
    }

    @Test
    void commentsDoNotBreakQuotedStringsAndValidFilesAreNotRewritten() throws Exception {
        Path path = directory.resolve("ena.json");
        String text = "// settings\n{\"enabled\":false, \"wolfFireProtection\":false, /* note */ \"note\":\"https://example.test/*text*/\"}";
        Files.writeString(path, text);
        assertTrue(EnaConfig.load(path));
        assertFalse(EnaConfig.get().enabled);
        assertEquals(text, Files.readString(path));
        assertNotSame(EnaConfig.get(), EnaConfig.loadForEditing());
        assertFalse(EnaConfig.get().wolfFireProtection);
    }

    @Test
    void addsWolfOptionOnceAndPreservesExistingSettingsAndComments() throws Exception {
        Path path = directory.resolve("ena.json");
        String original = "/* old { config */\r\n{\r\n  // operator settings\r\n"
                + "  \"horseFireProtection\": false, \"extra\": {\"note\": \"https://example.test\"}\r\n}\r\n";
        Files.writeString(path, original);
        assertTrue(EnaConfig.load(path));
        assertFalse(EnaConfig.get().horseFireProtection);
        assertFalse(EnaConfig.get().wolfFireProtection);
        String migrated = Files.readString(path);
        assertTrue(migrated.contains("\"wolfFireProtection\": false,\r\n"));
        assertEquals(original, migrated.replaceFirst("\\r\\n  // Protect tamed wolves[^\\r]*\\r\\n  \"wolfFireProtection\": false,\\r\\n", ""));
        assertTrue(EnaConfig.load(path));
        assertEquals(migrated, Files.readString(path));
    }

    @Test
    void addsWolfOptionToEmptyObjectWithoutTrailingComma() throws Exception {
        Path path = directory.resolve("ena.json");
        Files.writeString(path, "{ /* keep */ }");
        assertTrue(EnaConfig.load(path));
        assertFalse(EnaConfig.parse(Files.readString(path)).wolfFireProtection);
    }

    @Test
    void enabledWolfProtectionSurvivesLoadingAndEditorCopy() throws Exception {
        Path path = directory.resolve("ena.json");
        String original = "{\"wolfFireProtection\":true}";
        Files.writeString(path, original);
        assertTrue(EnaConfig.load(path));
        assertTrue(EnaConfig.loadForEditing().wolfFireProtection);
        assertEquals(original, Files.readString(path));
    }

    @Test
    void unreadablePathKeepsActiveConfig() throws Exception {
        Path path = directory.resolve("ena.json");
        Files.writeString(path, "{\"enabled\":false}");
        assertTrue(EnaConfig.load(path));
        EnaConfig previous = EnaConfig.get();
        assertFalse(EnaConfig.load(directory));
        assertSame(previous, EnaConfig.get());
    }
}
