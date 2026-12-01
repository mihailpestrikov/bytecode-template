package org.example.analyzer;

import org.example.analyzer.Report.Abc;
import org.example.analyzer.Report.ClassMetrics;
import org.example.analyzer.Report.Summary;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MetricsCalculatorTest {

    static class Base {
    }

    static class Child extends Base {
    }

    static class GrandChild extends Child {
    }

    static class ThreadChild extends Thread {
    }

    static class Calculator {
        static int counter = Integer.parseInt("0");

        int compute(int x, String s) {
            int y = x * 2;
            y++;
            if (s == null) {
                return y;
            }
            if (x > y) {
                y = s.length();
            }
            switch (y) {
                case 1: return 10;
                case 2: return 20;
                case 3: return 30;
                default: break;
            }
            switch (y) {
                case 1: return 1;
                case 1000: return 2;
                default: return 0;
            }
        }

        Runnable task() {
            return () -> { };
        }
    }

    interface Shape {
        double area();

        default String label() {
            return "shape";
        }
    }

    abstract static class Figure implements Shape {
        abstract String name();

        void draw() {
        }

        static void reset() {
        }

        private void validate() {
        }
    }

    static class Square extends Figure {
        @Override
        public double area() {
            return 1;
        }

        @Override
        public String label() {
            return "square";
        }

        @Override
        String name() {
            return "square";
        }

        void draw(int times) {
        }

        static void reset() {
        }

        private void validate() {
        }

        @Override
        public String toString() {
            return "square";
        }
    }

    interface Source<T> {
        T get();
    }

    interface TextSource {
        CharSequence get();
    }

    static class Text implements Source<String>, TextSource {
        @Override
        public String get() {
            return "text";
        }
    }

    static class Fields {
        static final int CONSTANT = 1;
        private String name;
        protected long count;
    }

    class Inner {
        Object outer() {
            return MetricsCalculatorTest.this;
        }
    }

    enum Color { RED, GREEN }

    record Point(int x, int y) {
    }

    @interface Marker {
    }

    @Test
    void inheritanceDepthCountsOnlyAnalyzedParents() throws IOException {
        Report report = analyze(Base.class, Child.class, GrandChild.class, ThreadChild.class);

        assertEquals(0, metrics(report, Base.class).inheritanceDepth());
        assertEquals(1, metrics(report, Child.class).inheritanceDepth());
        assertEquals(2, metrics(report, GrandChild.class).inheritanceDepth());
        assertEquals(0, metrics(report, ThreadChild.class).inheritanceDepth());
        assertEquals(2, report.summary().maxInheritanceDepth());
        assertEquals(0.75, report.summary().avgInheritanceDepth());
    }

    @Test
    void abcCountsAllMethodsWithBytecode() throws IOException {
        Abc abc = metrics(analyze(Calculator.class), Calculator.class).abc();

        assertEquals(new Abc(2, 4, 4), abc);
        assertEquals(6.0, abc.value());
    }

    @Test
    void projectAbcIsSumOfClasses() throws IOException {
        Report report = analyze(Calculator.class, Base.class);

        assertEquals(new Abc(2, 5, 4), report.summary().abc());
    }

    @Test
    void overriddenMethodsExcludeOverloadsStaticPrivateAndConstructors() throws IOException {
        Report report = analyze(Shape.class, Figure.class, Square.class);

        assertEquals(3, metrics(report, Square.class).overriddenMethods());
        assertEquals(0, metrics(report, Figure.class).overriddenMethods());
        assertEquals(1.5, report.summary().avgOverriddenMethods());
    }

    @Test
    void genericOverrideIsCountedOnceAndBridgesAreNot() throws IOException {
        Report report = analyze(Source.class, TextSource.class, Text.class);

        assertEquals(1, metrics(report, Text.class).overriddenMethods());
    }

    @Test
    void overridesCountOnlyAncestorsFromProject() throws IOException {
        Report report = analyze(Figure.class, Square.class);

        assertEquals(1, metrics(report, Square.class).overriddenMethods());
    }

    @Test
    void fieldsIncludeStaticAndSyntheticOnes() throws IOException {
        Report report = analyze(Fields.class, Inner.class, Color.class, Point.class);

        assertEquals(3, metrics(report, Fields.class).fields());
        assertEquals(1, metrics(report, Inner.class).fields());
        assertEquals(3, metrics(report, Color.class).fields());
        assertEquals(2, metrics(report, Point.class).fields());
        assertEquals(2.25, report.summary().avgFields());
    }

    @Test
    void interfacesAndAnnotationsAreNotReportedAsClasses() throws IOException {
        Report report = analyze(Shape.class, Marker.class, Figure.class, Color.class, Point.class);

        assertEquals(List.of(Color.class.getName(), Figure.class.getName(), Point.class.getName()),
                report.classes().stream().map(ClassMetrics::name).toList());
        assertEquals(3, report.summary().classCount());
    }

    @Test
    void sampleJarMatchesKotlinSource() throws IOException {
        Report report = new MetricsCalculator(JarReader.read(Path.of("src/main/resources/sample.jar"))).calculate();
        Summary summary = report.summary();

        assertEquals(8, summary.classCount());
        assertEquals(1, summary.maxInheritanceDepth());
        assertEquals(5.0 / 8, summary.avgInheritanceDepth());
        assertEquals(new Abc(6, 35, 7), summary.abc());
        assertEquals(6.0 / 8, summary.avgOverriddenMethods());
        assertEquals(7.0 / 8, summary.avgFields());
        assertEquals(new Abc(6, 20, 7), metrics(report, "AKt").abc());
    }

    private static Report analyze(Class<?>... types) throws IOException {
        List<ClassNode> nodes = new ArrayList<>();
        for (Class<?> type : types) {
            ClassNode node = new ClassNode();
            new ClassReader(type.getName()).accept(node, 0);
            nodes.add(node);
        }
        return new MetricsCalculator(nodes).calculate();
    }

    private static ClassMetrics metrics(Report report, Class<?> type) {
        return metrics(report, type.getName());
    }

    private static ClassMetrics metrics(Report report, String name) {
        return report.classes().stream().filter(c -> c.name().equals(name)).findFirst().orElseThrow();
    }
}
