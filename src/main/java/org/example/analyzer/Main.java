package org.example.analyzer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.example.analyzer.Report.ClassMetrics;
import org.example.analyzer.Report.Summary;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;

public final class Main {

    private static final String USAGE = "Usage: bytecode-template <input.jar> [output.json]";
    private static final String DEFAULT_OUTPUT = "report.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private Main() {
    }

    public static void main(String[] args) {
        System.exit(run(args));
    }

    static int run(String... args) {
        if (args.length < 1 || args.length > 2) {
            System.err.println(USAGE);
            return 2;
        }
        try {
            Path input = Path.of(args[0]);
            Path output = Path.of(args.length == 2 ? args[1] : DEFAULT_OUTPUT);
            Report report = new MetricsCalculator(JarReader.read(input)).calculate();
            print(report);
            write(report, output);
            System.out.println("JSON report: " + output.toAbsolutePath());
            return 0;
        } catch (IOException | InvalidPathException e) {
            System.err.println("Error: " + e.getMessage());
            return 1;
        }
    }

    private static void print(Report report) {
        System.out.printf("%5s %6s %6s %6s %8s %9s %6s  %s%n",
                "depth", "A", "B", "C", "ABC", "overrides", "fields", "class");
        for (ClassMetrics c : report.classes()) {
            System.out.printf(Locale.ROOT, "%5d %6d %6d %6d %8.2f %9d %6d  %s%n",
                    c.inheritanceDepth(), c.abc().assignments(), c.abc().branches(), c.abc().conditions(),
                    c.abc().value(), c.overriddenMethods(), c.fields(), c.name());
        }
        Summary s = report.summary();
        System.out.printf(Locale.ROOT, """

                Classes:                 %d
                Max inheritance depth:   %d
                Avg inheritance depth:   %.2f
                ABC:                     A=%d, B=%d, C=%d, ABC=%.2f
                Avg overridden methods:  %.2f
                Avg fields per class:    %.2f
                """,
                s.classCount(), s.maxInheritanceDepth(), s.avgInheritanceDepth(),
                s.abc().assignments(), s.abc().branches(), s.abc().conditions(), s.abc().value(),
                s.avgOverriddenMethods(), s.avgFields());
    }

    private static void write(Report report, Path output) throws IOException {
        Path directory = output.toAbsolutePath().getParent();
        if (directory != null) {
            Files.createDirectories(directory);
        }
        Files.writeString(output, GSON.toJson(report));
    }
}
