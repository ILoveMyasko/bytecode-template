package org.example;

import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.reflect.AccessFlag;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public class JarFileAnalyzer {

    public static ProjectReport analyze(JarFile jarFile) throws IOException {
        Map<String, ClassModel> classes = readClasses(jarFile);
        List<ClassMetrics> results = new ArrayList<>();

        for (ClassModel model : classes.values()) {
            if (model.flags().has(AccessFlag.INTERFACE)) {
                continue;
            }

            String name = model.thisClass().asInternalName().replace('/', '.');
            results.add(new ClassMetrics(name, depthOf(model, classes),
                    MethodOverrides.count(model, classes), model.fields().size(),
                    AbcMetrics.calculate(model)));
        }
        return ProjectReport.summarize(results);
    }

    private static Map<String, ClassModel> readClasses(JarFile jarFile) throws IOException {
        ClassFile classFile = ClassFile.of();
        Map<String, ClassModel> classes = new TreeMap<>();
        Enumeration<JarEntry> entries = jarFile.entries();

        while (entries.hasMoreElements()) {
            JarEntry entry = entries.nextElement();
            String path = entry.getName();
            String fileName = path.substring(path.lastIndexOf('/') + 1);
            if (!fileName.endsWith(".class") || fileName.equals("module-info.class")
                    || fileName.equals("package-info.class") || path.startsWith("META-INF/versions/")) {
                continue;
            }

            try (InputStream input = jarFile.getInputStream(entry)) {
                ClassModel model = classFile.parse(input.readAllBytes());
                classes.put(model.thisClass().asInternalName(), model);
            } catch (IllegalArgumentException e) {
                throw new IOException("Некорректный класс " + path + ": " + e.getMessage(), e);
            }
        }
        return classes;
    }

    private static int depthOf(ClassModel model, Map<String, ClassModel> classes) throws IOException {
        int depth = 0;
        Set<String> visited = new HashSet<>();
        while (model.superclass().isPresent()) {
            ClassEntry parent = model.superclass().get();
            String name = parent.asInternalName();
            model = classes.get(name);
            if (model == null) {
                break;
            }
            if (!visited.add(name)) {
                throw new IOException("Циклическое наследование у класса " + name);
            }
            depth++;
        }
        return depth;
    }
}
