package org.example.analyzer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.ClassNode;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.objectweb.asm.Opcodes.ACC_PUBLIC;
import static org.objectweb.asm.Opcodes.V21;

class JarReaderTest {

    @TempDir
    Path dir;

    @Test
    void readsClassFilesExceptModuleAndPackageInfo() throws IOException {
        Path jar = jar(Map.of(
                "app/Main.class", emptyClass("app/Main"),
                "module-info.class", emptyClass("module-info"),
                "app/package-info.class", emptyClass("app/package-info"),
                "META-INF/MANIFEST.MF", "Manifest-Version: 1.0\n".getBytes()));

        List<ClassNode> classes = JarReader.read(jar);

        assertEquals(List.of("app/Main"), classes.stream().map(node -> node.name).toList());
    }

    @Test
    void failsOnMissingFile() {
        assertThrows(FileNotFoundException.class, () -> JarReader.read(dir.resolve("missing.jar")));
    }

    @Test
    void failsOnFileThatIsNotJar() throws IOException {
        Path file = Files.writeString(dir.resolve("text.jar"), "not a zip archive");

        assertThrows(IOException.class, () -> JarReader.read(file));
    }

    @Test
    void failsOnCorruptedClassFile() throws IOException {
        Path jar = jar(Map.of("app/Broken.class", new byte[] {1, 2, 3}));

        IOException error = assertThrows(IOException.class, () -> JarReader.read(jar));
        assertTrue(error.getMessage().contains("app/Broken.class"));
    }

    private Path jar(Map<String, byte[]> entries) throws IOException {
        Path jar = dir.resolve("test.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                out.putNextEntry(new JarEntry(entry.getKey()));
                out.write(entry.getValue());
            }
        }
        return jar;
    }

    private static byte[] emptyClass(String name) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(V21, ACC_PUBLIC, name, null, "java/lang/Object", null);
        writer.visitEnd();
        return writer.toByteArray();
    }
}
