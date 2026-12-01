package org.example.analyzer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.zip.ZipException;

public final class JarReader {

    private JarReader() {
    }

    public static List<ClassNode> read(Path jar) throws IOException {
        if (!Files.isRegularFile(jar)) {
            throw new FileNotFoundException("JAR file not found: " + jar);
        }
        List<ClassNode> classes = new ArrayList<>();
        try (JarFile file = new JarFile(jar.toFile())) {
            for (JarEntry entry : file.stream().filter(JarReader::isClassFile).toList()) {
                try (InputStream in = file.getInputStream(entry)) {
                    classes.add(parse(in, entry.getName()));
                }
            }
        } catch (ZipException e) {
            throw new IOException("Invalid JAR file " + jar + ": " + e.getMessage(), e);
        }
        return classes;
    }

    private static boolean isClassFile(JarEntry entry) {
        String name = entry.getName();
        return name.endsWith(".class") && !name.endsWith("module-info.class") && !name.endsWith("package-info.class");
    }

    private static ClassNode parse(InputStream in, String entryName) throws IOException {
        try {
            ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node;
        } catch (RuntimeException e) {
            throw new IOException("Invalid class file " + entryName + ": " + e.getMessage(), e);
        }
    }
}
