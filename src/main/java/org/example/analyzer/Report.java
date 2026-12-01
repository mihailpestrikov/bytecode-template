package org.example.analyzer;

import java.util.List;

public record Report(Summary summary, List<ClassMetrics> classes) {

    public record Summary(
            int classCount,
            int maxInheritanceDepth,
            double avgInheritanceDepth,
            Abc abc,
            double avgOverriddenMethods,
            double avgFields) {
    }

    public record ClassMetrics(String name, int inheritanceDepth, Abc abc, int overriddenMethods, int fields) {
    }

    public record Abc(int assignments, int branches, int conditions, double value) {

        public static final Abc ZERO = new Abc(0, 0, 0);

        public Abc(int assignments, int branches, int conditions) {
            this(assignments, branches, conditions,
                    Math.sqrt(Math.pow(assignments, 2) + Math.pow(branches, 2) + Math.pow(conditions, 2)));
        }

        public Abc plus(Abc other) {
            return new Abc(assignments + other.assignments, branches + other.branches, conditions + other.conditions);
        }
    }
}
