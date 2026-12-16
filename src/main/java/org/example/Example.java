package org.example;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarFile;

public class Example {

    public static void main(String[] args) {
        try {
            run(args);
        } catch (IOException | IllegalArgumentException | SecurityException e) {
            System.err.println("Ошибка: " + e.getMessage());
            System.exit(1);
        }
    }

    static void run(String[] args) throws IOException {
        if (args.length < 1 || args.length > 2) {
            throw new IllegalArgumentException("Укажите путь к JAR и, при желании, путь для JSON.");
        }

        Path input = Path.of(args[0]);
        Path output = Path.of(args.length == 2 ? args[1] : "report.json");
        if (!Files.isRegularFile(input)) {
            throw new IOException("Не найден файл " + input);
        }
        if (Files.exists(output) && Files.isSameFile(input, output)) {
            throw new IOException("Нельзя записать отчёт поверх исходного JAR.");
        }

        ProjectReport report;
        try (JarFile jar = new JarFile(input.toFile())) {
            report = JarFileAnalyzer.analyze(jar);
        }

        if (output.getParent() != null) {
            Files.createDirectories(output.getParent());
        }
        ObjectMapper mapper = new ObjectMapper();
        mapper.writerWithDefaultPrettyPrinter().writeValue(output.toFile(), report);

        printReport(report);
        System.out.println("JSON сохранён в " + output);
    }

    private static void printReport(ProjectReport report) {
        System.out.println("Глубина  Методы  Поля     A     B     C       ABC  Класс");
        for (ClassMetrics metrics : report.classes()) {
            AbcMetrics abc = metrics.abc();
            System.out.printf("%7d %7d %5d %5d %5d %5d %9.2f  %s%n",
                    metrics.inheritanceDepth(), metrics.overriddenMethods(), metrics.fields(),
                    abc.assignments(), abc.branches(), abc.conditions(), abc.value(), metrics.name());
        }

        AbcMetrics abc = report.abc();
        System.out.println("Всего классов: " + report.classCount());
        System.out.println("Максимальная глубина наследования: " + report.maxInheritanceDepth());
        System.out.printf("Средняя глубина наследования: %.3f%n", report.averageInheritanceDepth());
        System.out.printf("Среднее число переопределённых методов: %.3f%n", report.averageOverriddenMethods());
        System.out.printf("Среднее число полей: %.3f%n", report.averageFields());
        System.out.printf("ABC проекта: %.3f (A = %d, B = %d, C = %d)%n",
                abc.value(), abc.assignments(), abc.branches(), abc.conditions());
    }
}
