package org.connecthub;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApplicationVersionTest {

    @Test
    void generatedBuildInfoMatchesVersionFile() throws Exception {
        String expectedVersion = Files.readString(Path.of("VERSION")).trim();
        assertTrue(expectedVersion.matches("[0-9]+\\.[0-9]+\\.[0-9]+"));

        Properties properties = new Properties();
        try (InputStream input = getClass().getResourceAsStream("/META-INF/build-info.properties")) {
            assertNotNull(input);
            properties.load(input);
        }
        assertEquals(expectedVersion, properties.getProperty("build.version"));
    }
}
