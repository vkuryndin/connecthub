package org.connecthub;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Checks compiled classes using the JDK's jdeps tool; no extra test dependency. */
class ArchitectureTest {
    private static final String PREFIX = "org.connecthub.";
    private static final Pattern EDGE = Pattern.compile("^\\s*(org\\.connecthub\\.\\S+)\\s+->\\s+(\\S+)\\s+.*$");

    @Test
    void packageAndModuleDependenciesAreAcyclicAndRespectLayers() throws Exception {
        Path classes = Path.of(ConnectHubApplication.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        String executable = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win") ? "jdeps.exe" : "jdeps";
        Path jdeps = Path.of(System.getProperty("java.home"), "bin", executable);
        assertTrue(Files.isRegularFile(jdeps), "Tests require a JDK containing jdeps");
        Path output = Files.createTempFile("connecthub-jdeps", ".txt");
        try {
            Process process = new ProcessBuilder(jdeps.toString(), "--ignore-missing-deps", "-verbose:class", "-filter:none", classes.toString())
                    .redirectErrorStream(true).redirectOutput(output.toFile()).start();
            if (!process.waitFor(30, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                fail("jdeps timed out");
            }
            String report = Files.readString(output);
            assertEquals(0, process.exitValue(), report);
            Map<String, Set<String>> packages = new TreeMap<>();
            Map<String, Set<String>> modules = new TreeMap<>();
            List<String> violations = new ArrayList<>();
            int edges = 0;
            for (String line : report.lines().toList()) {
                var match = EDGE.matcher(line);
                if (!match.matches()) continue;
                String from = match.group(1), to = match.group(2);
                edges++;
                String fromPackage = packageOf(from);
                boolean http = fromPackage.endsWith(".http");
                boolean service = from.endsWith("Service") || from.contains("Service$");
                boolean repository = from.endsWith("Repository") || from.contains("Repository$");
                if (http && (to.contains(".persistence.") || to.startsWith("org.hibernate."))) violations.add(from + " -> " + to);
                if (service && (to.startsWith("io.javalin.") || to.contains(".http."))) violations.add(from + " -> " + to);
                if (repository && (to.contains(".http.") || to.equals("org.connecthub.common.TransactionManager") ||
                        to.equals("org.hibernate.Transaction") || to.equals("org.hibernate.SessionFactory") ||
                        (to.endsWith("Repository") && !from.equals(to)))) violations.add(from + " -> " + to);
                if (!to.startsWith(PREFIX)) continue;
                String toPackage = packageOf(to);
                if (fromPackage.startsWith(PREFIX + "common") && functionalModule(toPackage) != null) violations.add(from + " -> " + to);
                add(packages, fromPackage, toPackage);
                String sourceModule = functionalModule(fromPackage), targetModule = functionalModule(toPackage);
                if (sourceModule != null && targetModule != null) add(modules, sourceModule, targetModule);
            }
            assertTrue(edges > 0, "No dependency edges parsed from jdeps: " + report);
            assertTrue(violations.isEmpty(), String.join("\n", violations));
            assertAcyclic(packages);
            assertAcyclic(modules);
        } finally {
            Files.deleteIfExists(output);
        }
    }

    private static String packageOf(String name) { return name.substring(0, name.lastIndexOf('.')); }
    private static String functionalModule(String name) {
        for (String module : List.of("user", "friendship", "referral")) {
            if (name.equals(PREFIX + module) || name.startsWith(PREFIX + module + ".")) return module;
        }
        return null;
    }
    private static void add(Map<String, Set<String>> graph, String from, String to) {
        graph.computeIfAbsent(from, key -> new TreeSet<>());
        graph.computeIfAbsent(to, key -> new TreeSet<>());
        if (!from.equals(to)) graph.get(from).add(to);
    }
    private static void assertAcyclic(Map<String, Set<String>> graph) {
        Set<String> done = new HashSet<>();
        for (String node : graph.keySet()) visit(node, graph, done, new LinkedHashSet<>());
    }
    private static void visit(String node, Map<String, Set<String>> graph, Set<String> done, Set<String> path) {
        if (done.contains(node)) return;
        assertTrue(path.add(node), "Dependency cycle: " + path + " -> " + node);
        for (String next : graph.getOrDefault(node, Set.of())) visit(next, graph, done, path);
        path.remove(node);
        done.add(node);
    }
}
