package org.example;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JarFileAnalyzerTest {

    @TempDir
    Path tempDir;

    @Test
    void followsSuperclassChainWhenChildrenAppearFirst() throws IOException {
        ProjectReport report = analyze(Grandchild.class, Child.class, Sibling.class, Base.class);
        assertEquals(2, report.maxInheritanceDepth());
        assertEquals(1.0, report.averageInheritanceDepth());
    }

    @Test
    void interfacesAffectOverridesButNotClassDepth() throws IOException {
        ProjectReport report = analyze(Mixed.class, Base.class, ChildInterface.class, RootInterface.class);
        assertEquals(2, report.classCount());
        assertEquals(1, report.maxInheritanceDepth());
        assertEquals(0.5, report.averageInheritanceDepth());
        assertEquals(0.5, report.averageOverriddenMethods());
    }

    @Test
    void usesZeroWhenEveryParentIsOutsideTheJar() throws IOException {
        ProjectReport report = analyze(Mixed.class);
        assertEquals(0, report.maxInheritanceDepth());
        assertEquals(0, report.averageOverriddenMethods());
    }

    @Test
    void excludesInterfaceOnlyChainsFromTheMaximum() throws IOException {
        ProjectReport report = analyze(ChildInterface.class, RootInterface.class);
        assertEquals(0, report.classCount());
        assertEquals(0, report.maxInheritanceDepth());
        assertEquals(0, report.averageInheritanceDepth());
        assertEquals(0, report.averageOverriddenMethods());
        assertEquals(0, report.averageFields());
    }

    @Test
    void countsOnlyRealOverridesAndCountsEachOnce() throws IOException {
        ProjectReport report = analyze(Base.class, Child.class, Grandchild.class,
                ChildInterface.class, RootInterface.class, AnotherInterface.class);
        assertEquals(2, metrics(report, Grandchild.class).overriddenMethods());
        assertEquals(2.0 / 3, report.averageOverriddenMethods());
    }

    @Test
    void countsGenericImplementationButNotItsBridge() throws IOException {
        ProjectReport report = analyze(Receiver.class, StringReceiver.class);
        assertEquals(1, metrics(report, StringReceiver.class).overriddenMethods());
        assertEquals(0, analyze(StringReceiver.class).averageOverriddenMethods());
    }

    @Test
    void countsDeclaredFieldsIncludingStaticAndGeneratedOnes() throws IOException {
        ProjectReport report = analyze(Base.class, Child.class, Point.class, Color.class);
        assertEquals(4, report.classCount());
        assertEquals(2, metrics(report, Base.class).fields());
        assertEquals(0, metrics(report, Child.class).fields());
        assertEquals(2, metrics(report, Point.class).fields());
        assertEquals(3, metrics(report, Color.class).fields());
        assertEquals(1.75, report.averageFields());
    }

    @Test
    void countsStoresCallsAndConditionsIncludingInitializers() throws IOException {
        AbcMetrics abc = analyze(Operations.class).abc();
        assertEquals(new AbcMetrics(1, 2, 3), abc);
        assertEquals(Math.sqrt(14), abc.value());
    }

    @Test
    void countsInvokeDynamic() throws IOException {
        assertEquals(new AbcMetrics(0, 2, 0), analyze(Concatenation.class).abc());
    }

    @Test
    void reportsDamagedClass() throws IOException {
        Path path = tempDir.resolve("damaged.jar");
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(path))) {
            jar.putNextEntry(new JarEntry("Broken.class"));
            jar.write(new byte[]{1, 2, 3});
            jar.closeEntry();
        }
        try (JarFile jar = new JarFile(path.toFile())) {
            assertThrows(IOException.class, () -> JarFileAnalyzer.analyze(jar));
        }
    }

    @Test
    void skipsMetadataAndVersionedEntries() throws IOException {
        Path path = tempDir.resolve("metadata.jar");
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(path))) {
            for (String name : new String[]{"module-info.class", "a/package-info.class",
                    "META-INF/versions/11/B.class", "file.txt"}) {
                jar.putNextEntry(new JarEntry(name));
                jar.closeEntry();
            }
        }
        try (JarFile jar = new JarFile(path.toFile())) {
            assertEquals(0, JarFileAnalyzer.analyze(jar).classCount());
        }
    }

    private ClassMetrics metrics(ProjectReport report, Class<?> fixture) {
        return report.classes().stream()
                .filter(metrics -> metrics.name().equals(fixture.getName()))
                .findFirst().orElseThrow();
    }

    private ProjectReport analyze(Class<?>... fixtures) throws IOException {
        Path jarPath = tempDir.resolve("fixtures.jar");
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(jarPath))) {
            for (Class<?> fixture : fixtures) {
                String path = fixture.getName().replace('.', '/') + ".class";
                try (InputStream input = fixture.getResourceAsStream("/" + path)) {
                    jar.putNextEntry(new JarEntry(path));
                    input.transferTo(jar);
                    jar.closeEntry();
                }
            }
        }

        try (JarFile jar = new JarFile(jarPath.toFile())) {
            return JarFileAnalyzer.analyze(jar);
        }
    }

    static abstract class Base {
        static int shared;
        int number;

        Number value() { return 1; }
        void print(int n) {}
        private void hidden() {}
        static void helper() {}
    }

    static class Child extends Base {}
    static class Sibling extends Base {}

    interface RootInterface { void run(); }
    interface ChildInterface extends RootInterface {}
    interface AnotherInterface { void run(); }

    static class Mixed extends Base implements ChildInterface {
        public void run() {}
    }

    static class Grandchild extends Child implements ChildInterface, AnotherInterface {
        @Override public void run() {}
        @Override Integer value() { return 2; }
        void print(String text) {}
        void hidden() {}
        static void helper() {}
    }

    interface Receiver<T> { void accept(T item); }
    static class StringReceiver implements Receiver<String> {
        public void accept(String item) {}
    }

    record Point(int x, int y) {}
    enum Color { RED, BLUE }

    static class Operations {
        static int number = init();

        static int init() { return 1; }

        int compute(Object obj, int n) {
            int result = n;
            if (obj == null) {
                result++;
            }
            switch (n) {
                case 1: return 1;
                case 2: return 2;
                case 3: return 3;
                case 4: return 4;
            }
            switch (result) {
                case 10: return 5;
                case 10000: return 6;
                default: return 0;
            }
        }
    }

    static class Concatenation {
        String format(int n) { return "n=" + n; }
    }
}
