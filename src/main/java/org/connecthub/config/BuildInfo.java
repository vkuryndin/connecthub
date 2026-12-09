package org.connecthub.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public record BuildInfo(String version, String swaggerVersion) {
    public static BuildInfo load() {
        Properties properties = new Properties();
        try (InputStream stream = BuildInfo.class.getResourceAsStream("/META-INF/build-info.properties")) {
            if (stream == null) throw new IllegalStateException("Build info is missing; run Gradle classes");
            properties.load(stream);
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot read build info", ex);
        }
        String version = properties.getProperty("build.version");
        String swagger = properties.getProperty("build.swagger.version");
        if (version == null || swagger == null) throw new IllegalStateException("Incomplete build info");
        return new BuildInfo(version, swagger);
    }
}
