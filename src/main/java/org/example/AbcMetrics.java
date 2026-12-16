package org.example;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.Instruction;
import java.lang.classfile.MethodModel;
import java.lang.classfile.Opcode;

public record AbcMetrics(int assignments, int branches, int conditions) {

    public static AbcMetrics calculate(ClassModel model) {
        int a = 0;
        int b = 0;
        int c = 0;

        for (MethodModel method : model.methods()) {
            if (method.code().isEmpty()) {
                continue;
            }

            for (CodeElement element : method.code().get()) {
                if (!(element instanceof Instruction instruction)) {
                    continue;
                }

                Opcode opcode = instruction.opcode();
                switch (opcode.kind()) {
                    case STORE -> a++;
                    case INVOKE, INVOKE_DYNAMIC -> b++;
                    case TABLE_SWITCH, LOOKUP_SWITCH -> c++;
                    case BRANCH -> {
                        if (opcode.name().startsWith("IF")) {
                            c++;
                        }
                    }
                }
            }
        }
        return new AbcMetrics(a, b, c);
    }

    public AbcMetrics plus(AbcMetrics other) {
        return new AbcMetrics(assignments + other.assignments,
                branches + other.branches, conditions + other.conditions);
    }

    @JsonProperty
    public double value() {
        return Math.sqrt((double) assignments * assignments
                + (double) branches * branches + (double) conditions * conditions);
    }
}
