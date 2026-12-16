package org.example;

import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.MethodModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.reflect.AccessFlag;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

class MethodOverrides {

    static int count(ClassModel model, Map<String, ClassModel> classes) {
        Set<ClassModel> ancestors = new HashSet<>();
        collectAncestors(model, classes, ancestors);

        Set<String> inherited = new HashSet<>();
        String packageName = model.thisClass().asSymbol().packageName();
        for (ClassModel ancestor : ancestors) {
            boolean samePackage = ancestor.thisClass().asSymbol().packageName().equals(packageName);
            for (MethodModel method : ancestor.methods()) {
                boolean visible = samePackage || method.flags().has(AccessFlag.PUBLIC)
                        || method.flags().has(AccessFlag.PROTECTED);
                if (visible && canOverride(method)) {
                    inherited.add(signature(method));
                }
            }
        }

        addBridgeTargets(model, inherited);
        int count = 0;
        for (MethodModel method : model.methods()) {
            if (canOverride(method) && inherited.contains(signature(method))) {
                count++;
            }
        }
        return count;
    }

    private static void collectAncestors(ClassModel model, Map<String, ClassModel> classes,
                                         Set<ClassModel> ancestors) {
        var parents = new ArrayList<>(model.interfaces());
        model.superclass().ifPresent(parents::add);
        for (ClassEntry entry : parents) {
            ClassModel parent = classes.get(entry.asInternalName());
            if (parent != null && ancestors.add(parent)) {
                collectAncestors(parent, classes, ancestors);
            }
        }
    }

    private static void addBridgeTargets(ClassModel model, Set<String> inherited) {
        for (MethodModel method : model.methods()) {
            if (!method.flags().has(AccessFlag.BRIDGE) || !inherited.contains(signature(method))
                    || method.code().isEmpty()) {
                continue;
            }
            for (CodeElement element : method.code().get()) {
                if (element instanceof InvokeInstruction call
                        && call.owner().equals(model.thisClass()) && call.name().equals(method.methodName())) {
                    inherited.add(signature(call.name().stringValue(), call.type().stringValue()));
                }
            }
        }
    }

    private static boolean canOverride(MethodModel method) {
        return !method.methodName().stringValue().startsWith("<")
                && !method.flags().has(AccessFlag.STATIC)
                && !method.flags().has(AccessFlag.PRIVATE)
                && !method.flags().has(AccessFlag.SYNTHETIC)
                && !method.flags().has(AccessFlag.BRIDGE);
    }

    private static String signature(MethodModel method) {
        return signature(method.methodName().stringValue(), method.methodType().stringValue());
    }

    private static String signature(String name, String descriptor) {
        return name + descriptor.substring(0, descriptor.indexOf(')') + 1);
    }
}
