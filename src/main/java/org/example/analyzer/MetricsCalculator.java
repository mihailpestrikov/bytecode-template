package org.example.analyzer;

import org.example.analyzer.Report.Abc;
import org.example.analyzer.Report.ClassMetrics;
import org.example.analyzer.Report.Summary;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.objectweb.asm.Opcodes.*;

public final class MetricsCalculator {

    private static final Set<Integer> ASSIGNMENTS = Set.of(ISTORE, LSTORE, FSTORE, DSTORE, ASTORE);
    private static final Set<Integer> BRANCHES =
            Set.of(INVOKEVIRTUAL, INVOKESTATIC, INVOKESPECIAL, INVOKEINTERFACE, INVOKEDYNAMIC);
    private static final Set<Integer> CONDITIONS = Set.of(
            IFEQ, IFNE, IFLT, IFGE, IFGT, IFLE,
            IF_ICMPEQ, IF_ICMPNE, IF_ICMPLT, IF_ICMPGE, IF_ICMPGT, IF_ICMPLE, IF_ACMPEQ, IF_ACMPNE,
            IFNULL, IFNONNULL, TABLESWITCH, LOOKUPSWITCH);

    private final Map<String, ClassNode> types = new HashMap<>();

    public MetricsCalculator(Collection<ClassNode> nodes) {
        nodes.forEach(node -> types.putIfAbsent(node.name, node));
    }

    public Report calculate() {
        List<ClassMetrics> classes = types.values().stream()
                .filter(node -> (node.access & ACC_INTERFACE) == 0)
                .sorted(Comparator.comparing(node -> node.name))
                .map(this::measure)
                .toList();
        return new Report(summarize(classes), classes);
    }

    private ClassMetrics measure(ClassNode node) {
        return new ClassMetrics(node.name.replace('/', '.'), inheritanceDepth(node), abc(node),
                overriddenMethods(node), node.fields.size());
    }

    private int inheritanceDepth(ClassNode node) {
        int depth = 0;
        for (ClassNode parent = types.get(node.superName); parent != null; parent = types.get(parent.superName)) {
            depth++;
        }
        return depth;
    }

    private static Abc abc(ClassNode node) {
        List<Integer> opcodes = node.methods.stream()
                .flatMap(method -> Arrays.stream(method.instructions.toArray()))
                .map(AbstractInsnNode::getOpcode)
                .toList();
        return new Abc(count(opcodes, ASSIGNMENTS), count(opcodes, BRANCHES), count(opcodes, CONDITIONS));
    }

    private static int count(List<Integer> opcodes, Set<Integer> group) {
        return (int) opcodes.stream().filter(group::contains).count();
    }

    private int overriddenMethods(ClassNode node) {
        Set<String> inherited = ancestors(node).stream()
                .flatMap(ancestor -> ancestor.methods.stream())
                .filter(MetricsCalculator::isOverridable)
                .map(MetricsCalculator::signature)
                .collect(Collectors.toCollection(HashSet::new));
        List<String> bridgeTargets = node.methods.stream()
                .filter(method -> (method.access & ACC_BRIDGE) != 0 && inherited.contains(signature(method)))
                .flatMap(bridge -> bridgeTarget(bridge).stream())
                .toList();
        inherited.addAll(bridgeTargets);
        return (int) node.methods.stream()
                .filter(method -> isOverridable(method) && (method.access & (ACC_SYNTHETIC | ACC_BRIDGE)) == 0)
                .filter(method -> inherited.contains(signature(method)))
                .count();
    }

    private Set<ClassNode> ancestors(ClassNode node) {
        Set<ClassNode> ancestors = new HashSet<>();
        Deque<String> queue = new ArrayDeque<>(supertypes(node));
        while (!queue.isEmpty()) {
            ClassNode ancestor = types.get(queue.poll());
            if (ancestor != null && ancestors.add(ancestor)) {
                queue.addAll(supertypes(ancestor));
            }
        }
        return ancestors;
    }

    private static List<String> supertypes(ClassNode node) {
        return Stream.concat(Stream.ofNullable(node.superName), node.interfaces.stream()).toList();
    }

    private static Optional<String> bridgeTarget(MethodNode bridge) {
        return Arrays.stream(bridge.instructions.toArray())
                .filter(MethodInsnNode.class::isInstance)
                .map(MethodInsnNode.class::cast)
                .filter(call -> call.name.equals(bridge.name))
                .map(call -> call.name + call.desc)
                .findFirst();
    }

    private static boolean isOverridable(MethodNode method) {
        return (method.access & (ACC_STATIC | ACC_PRIVATE)) == 0 && !method.name.startsWith("<");
    }

    private static String signature(MethodNode method) {
        return method.name + method.desc;
    }

    private static Summary summarize(List<ClassMetrics> classes) {
        return new Summary(
                classes.size(),
                classes.stream().mapToInt(ClassMetrics::inheritanceDepth).max().orElse(0),
                classes.stream().mapToInt(ClassMetrics::inheritanceDepth).average().orElse(0),
                classes.stream().map(ClassMetrics::abc).reduce(Abc.ZERO, Abc::plus),
                classes.stream().mapToInt(ClassMetrics::overriddenMethods).average().orElse(0),
                classes.stream().mapToInt(ClassMetrics::fields).average().orElse(0));
    }
}
