package org.example;

public record ClassMetrics(
        String name,
        int inheritanceDepth,
        int overriddenMethods,
        int fields,
        AbcMetrics abc
) {}
