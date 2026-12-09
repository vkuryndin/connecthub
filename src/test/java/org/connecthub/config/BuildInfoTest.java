package org.connecthub.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class BuildInfoTest {
    @Test
    void loadsApplicationVersionFromGeneratedMetadata() throws Exception {
        var build = BuildInfo.load();
        assertEquals(Files.readString(Path.of("VERSION")).trim(), build.version());
        assertNotNull(build.swaggerVersion());
        assertFalse(build.swaggerVersion().isBlank());
    }
}
