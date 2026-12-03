package org.gradle.wrapper;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class GradleWrapperMain {
    public static void main(String[] args) throws Exception {
        Path projectDir = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        Path propertiesPath = projectDir.resolve("gradle/wrapper/gradle-wrapper.properties");
        if (!Files.isRegularFile(propertiesPath)) {
            throw new IllegalStateException("Не найден gradle/wrapper/gradle-wrapper.properties");
        }

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(propertiesPath)) {
            properties.load(input);
        }

        String distributionUrl = properties.getProperty("distributionUrl").replace("\\:", ":");
        String checksum = properties.getProperty("distributionSha256Sum", "").trim();
        String archiveName = Paths.get(new URI(distributionUrl).getPath()).getFileName().toString();
        String distributionName = archiveName.endsWith(".zip")
                ? archiveName.substring(0, archiveName.length() - 4) : archiveName;

        Path distributionsDir = Paths.get(System.getProperty("user.home"), ".gradle", "wrapper", "dists", distributionName, "httplab-bootstrap");
        Path gradleHome = distributionsDir.resolve(distributionName);
        boolean windows = System.getProperty("os.name").toLowerCase().contains("win");
        Path gradleExecutable = gradleHome.resolve(windows ? "bin/gradle.bat" : "bin/gradle");

        if (!Files.isRegularFile(gradleExecutable)) {
            Files.createDirectories(distributionsDir);
            Path archive = distributionsDir.resolve(archiveName);
            download(new URL(distributionUrl), archive);
            if (!checksum.isEmpty() && !checksum.equalsIgnoreCase(sha256(archive))) {
                Files.deleteIfExists(archive);
                throw new SecurityException("SHA-256 дистрибутива Gradle не совпадает с указанным в gradle-wrapper.properties");
            }
            unzip(archive, distributionsDir);
            Files.deleteIfExists(archive);
            if (!Files.isRegularFile(gradleExecutable)) {
                throw new IOException("Не найден исполняемый файл Gradle: " + gradleExecutable);
            }
            if (!windows) gradleExecutable.toFile().setExecutable(true);
        }

        List<String> command = new ArrayList<>();
        if (windows) {
            command.add("cmd.exe");
            command.add("/c");
        }
        command.add(gradleExecutable.toString());
        for (String arg : args) command.add(arg);

        Process process = new ProcessBuilder(command)
                .directory(projectDir.toFile())
                .inheritIO()
                .start();
        System.exit(process.waitFor());
    }

    private static void download(URL url, Path target) throws IOException {
        System.out.println("Downloading " + url);
        Path temp = target.resolveSibling(target.getFileName() + ".part");
        try (InputStream input = new BufferedInputStream(url.openStream());
             OutputStream output = Files.newOutputStream(temp)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
        } catch (IOException error) {
            Files.deleteIfExists(temp);
            throw error;
        }
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
    }

    private static String sha256(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = new BufferedInputStream(Files.newInputStream(file))) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) digest.update(buffer, 0, read);
        }
        StringBuilder result = new StringBuilder();
        for (byte value : digest.digest()) result.append(String.format("%02x", value));
        return result.toString();
    }

    private static void unzip(Path archive, Path destination) throws IOException {
        try (ZipInputStream input = new ZipInputStream(new BufferedInputStream(Files.newInputStream(archive)))) {
            ZipEntry entry;
            while ((entry = input.getNextEntry()) != null) {
                Path output = destination.resolve(entry.getName()).normalize();
                if (!output.startsWith(destination.normalize())) throw new IOException("Недопустимый путь в архиве Gradle");
                if (entry.isDirectory()) {
                    Files.createDirectories(output);
                } else {
                    Files.createDirectories(output.getParent());
                    Files.copy(input, output, StandardCopyOption.REPLACE_EXISTING);
                }
                input.closeEntry();
            }
        }
    }
}
