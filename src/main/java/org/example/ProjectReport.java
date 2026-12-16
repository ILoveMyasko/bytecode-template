package org.example;

import java.util.List;

public record ProjectReport(
        int classCount,
        int maxInheritanceDepth,
        double averageInheritanceDepth,
        double averageOverriddenMethods,
        double averageFields,
        AbcMetrics abc,
        List<ClassMetrics> classes
) {
    public static ProjectReport summarize(List<ClassMetrics> classes) {
        int maxDepth = 0;
        int totalDepth = 0;
        int totalOverrides = 0;
        int totalFields = 0;
        AbcMetrics totalAbc = new AbcMetrics(0, 0, 0);

        for (ClassMetrics metrics : classes) {
            maxDepth = Math.max(maxDepth, metrics.inheritanceDepth());
            totalDepth += metrics.inheritanceDepth();
            totalOverrides += metrics.overriddenMethods();
            totalFields += metrics.fields();
            totalAbc = totalAbc.plus(metrics.abc());
        }

        int count = classes.size();
        return new ProjectReport(count, maxDepth, average(totalDepth, count),
                average(totalOverrides, count), average(totalFields, count), totalAbc, classes);
    }

    private static double average(int sum, int count) {
        return count == 0 ? 0 : (double) sum / count;
    }
}
