package io.princeofspace.gradle;

import com.google.gson.JsonParser;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.FileCollection;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Classpath;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;
import org.gradle.process.ExecOperations;
import org.gradle.work.DisableCachingByDefault;
import org.w3c.dom.Element;

import javax.inject.Inject;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarFile;
import java.util.zip.ZipFile;

@DisableCachingByDefault(because = "Verifies staged release artifacts and runs external verification tools")
public abstract class VerifyCentralBundles extends DefaultTask {
    private static final String LEGACY_GROUP = "io.github.agustafson.princeofspace";
    private static final String SPACE_FORMAT_GROUP = "io.github.space-format.prince-of-space";
    private static final String LEGACY_PACKAGE = "io.princeofspace";
    private static final String SPACE_FORMAT_PACKAGE = "io.github.spaceformat.princeofspace";
    private static final String INPUT = "class Example { int x=1; }";
    private static final Map<String, String> ENTRY_POINTS = Map.of(
        "core", "Formatter", "bundled", "Formatter", "spotless", "spotless/PrinceOfSpaceStep", "cli", "cli/Main");

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getLegacyBundle();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getSpaceFormatBundle();

    @Input
    public abstract Property<String> getReleaseVersion();

    @Classpath
    public abstract ConfigurableFileCollection getLegacyRuntime();

    @Classpath
    public abstract ConfigurableFileCollection getSpaceFormatRuntime();

    @Optional
    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getSpotlessSample();

    @Inject
    protected abstract ExecOperations getExecOperations();

    @TaskAction
    public void verify() throws Exception {
        String version = getReleaseVersion().get();
        boolean smoke = getSpotlessSample().isPresent();
        Path scratch = Files.createTempDirectory(getTemporaryDir().toPath(), "verification-");
        Path repository = scratch.resolve("repository");
        verifyBundle(getLegacyBundle().get().getAsFile().toPath(), repository, LEGACY_GROUP, LEGACY_PACKAGE, version, smoke);
        verifyBundle(getSpaceFormatBundle().get().getAsFile().toPath(), repository, SPACE_FORMAT_GROUP, SPACE_FORMAT_PACKAGE, version, smoke);
        if (smoke) {
            Path sample = getSpotlessSample().get().getAsFile().toPath();
            require(Files.readString(sample).contains("int x = 1;"), "Built-in Spotless did not format " + sample);
            verifyRuntime(classpath(getLegacyRuntime()), LEGACY_PACKAGE, true);
            verifyRuntime(classpath(getSpaceFormatRuntime()), SPACE_FORMAT_PACKAGE, true);
            verifyMaven(scratch, repository, LEGACY_GROUP, version);
            verifyMaven(scratch, repository, SPACE_FORMAT_GROUP, version);
        }
    }

    private void verifyBundle(Path bundle, Path repository, String group, String packageName, String version,
                              boolean verifySignatures) throws Exception {
        boolean legacy = packageName.equals(LEGACY_PACKAGE);
        String groupPath = group.replace('.', '/') + "/";
        String packagePath = packageName.replace('.', '/') + "/";
        try (var zip = new ZipFile(bundle.toFile())) {
            require(zip.stream().filter(entry -> !entry.isDirectory()).allMatch(entry -> entry.getName().startsWith(groupPath)),
                "Unexpected group in " + bundle);
            for (String suffix : List.of("core", "bundled", "spotless", "cli")) {
                String artifact = "prince-of-space-" + suffix;
                String path = groupPath + artifact + "/" + version + "/" + artifact + "-" + version;
                boolean thin = suffix.equals("core") || suffix.equals("spotless");
                var extensions = new ArrayList<>(List.of(".jar", "-sources.jar", "-javadoc.jar", ".pom"));
                if (thin) extensions.add(".module");
                for (String extension : extensions) {
                    verifyFile(zip, path + extension, repository, verifySignatures);
                }
                verifyPom(repository.resolve(path + ".pom"), group, artifact, version, suffix);
                if (thin) verifyModule(repository.resolve(path + ".module"), group, artifact, version, suffix);

                String entry = packagePath + ENTRY_POINTS.get(suffix);
                Path binary = repository.resolve(path + ".jar");
                try (var jar = new JarFile(binary.toFile())) {
                    require(jar.getEntry(entry + ".class") != null, "Missing " + entry + " in " + binary);
                    if (!legacy) {
                        require(jar.stream().noneMatch(item -> item.getName().contains("io/princeofspace/")),
                            "Legacy package paths in " + binary);
                    }
                    if (thin) {
                        require(jar.getEntry("com/github/javaparser/JavaParser.class") == null, "Bundled dependency in " + binary);
                    }
                }
                if (!legacy || !suffix.equals("bundled")) {
                    verifyJarEntry(repository.resolve(path + "-sources.jar"), entry + ".java");
                    verifyJarEntry(repository.resolve(path + "-javadoc.jar"), entry + ".html");
                }
                if (suffix.equals("cli")) verifyCli(binary);
                if (suffix.equals("bundled")) verifyRuntime(new URL[] {binary.toUri().toURL()}, packageName, false);
            }
        }
        getLogger().lifecycle("Verified {}", bundle.getFileName());
    }

    private void verifyFile(ZipFile zip, String entry, Path repository, boolean verifySignature) throws Exception {
        byte[] bytes = zipBytes(zip, entry);
        Files.createDirectories(repository.resolve(entry).getParent());
        for (var checksum : Map.of(".md5", "MD5", ".sha1", "SHA-1").entrySet()) {
            String expected = new String(zipBytes(zip, entry + checksum.getKey()), StandardCharsets.US_ASCII).strip();
            String actual = HexFormat.of().formatHex(MessageDigest.getInstance(checksum.getValue()).digest(bytes));
            require(actual.equals(expected), "Invalid checksum for " + entry);
            Files.writeString(repository.resolve(entry + checksum.getKey()), expected);
        }
        byte[] signature = zipBytes(zip, entry + ".asc");
        require(new String(signature, StandardCharsets.US_ASCII).startsWith("-----BEGIN PGP SIGNATURE-----"), "Invalid signature for " + entry);
        Path file = Files.write(repository.resolve(entry), bytes);
        if (verifySignature) {
            Path sigFile = Files.write(repository.resolve(entry + ".asc"), signature);
            var output = new ByteArrayOutputStream();
            var result = getExecOperations().exec(spec -> {
                spec.commandLine("gpg", "--batch", "--verify", sigFile, file);
                spec.setStandardOutput(output);
                spec.setErrorOutput(output);
                spec.setIgnoreExitValue(true);
            });
            require(result.getExitValue() == 0, "Signature verification failed for " + file + "\n" + output.toString(StandardCharsets.UTF_8));
        }
    }

    private static void verifyPom(Path pom, String group, String artifact, String version, String suffix) throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        var project = factory.newDocumentBuilder().parse(pom.toFile()).getDocumentElement();
        require(pomText(project, "groupId").equals(group) && pomText(project, "artifactId").equals(artifact)
            && pomText(project, "version").equals(version), "Unexpected coordinates in " + pom);
        require(project.getElementsByTagName("relocation").getLength() == 0, "Unexpected Maven redirect in " + pom);
        var dependencies = project.getElementsByTagName("dependency");
        Set<String> scopes = new HashSet<>();
        for (int index = 0; index < dependencies.getLength(); index++) {
            var dependency = (Element) dependencies.item(index);
            String id = pomText(dependency, "groupId") + ":" + pomText(dependency, "artifactId");
            if (id.equals(group + ":prince-of-space-core")) {
                require(pomText(dependency, "version").equals(version), "Wrong core version in " + pom);
            }
            scopes.add(id + ":" + pomText(dependency, "scope"));
        }
        var expected = switch (suffix) {
            case "core" -> Set.of("org.jspecify:jspecify:compile", "org.slf4j:slf4j-api:compile", "com.github.javaparser:javaparser-core:runtime");
            case "spotless" -> Set.of("com.diffplug.spotless:spotless-lib:runtime", group + ":prince-of-space-core:runtime");
            default -> Set.of();
        };
        require(scopes.equals(expected), "Unexpected dependencies in " + pom + " " + scopes);
    }

    private static void verifyModule(Path module, String group, String artifact, String version, String suffix) throws Exception {
        var metadata = JsonParser.parseString(Files.readString(module)).getAsJsonObject();
        var component = metadata.getAsJsonObject("component");
        require(component.get("group").getAsString().equals(group) && component.get("module").getAsString().equals(artifact)
            && component.get("version").getAsString().equals(version), "Unexpected coordinates in " + module);
        for (var item : metadata.getAsJsonArray("variants")) {
            var variant = item.getAsJsonObject();
            var attributes = variant.getAsJsonObject("attributes");
            if (!attributes.get("org.gradle.category").getAsString().equals("library")) continue;
            String usage = attributes.get("org.gradle.usage").getAsString();
            var dependencies = variant.getAsJsonArray("dependencies");
            Set<String> ids = new HashSet<>();
            if (dependencies != null) {
                for (var dependency : dependencies) {
                    var element = dependency.getAsJsonObject();
                    String id = element.get("group").getAsString() + ":" + element.get("module").getAsString();
                    if (id.equals(group + ":prince-of-space-core")) {
                        require(element.getAsJsonObject("version").get("requires").getAsString().equals(version),
                            "Wrong core version in " + module);
                    }
                    ids.add(id);
                }
            }
            var expected = new HashSet<String>();
            if (suffix.equals("core")) expected.addAll(Set.of("org.jspecify:jspecify", "org.slf4j:slf4j-api"));
            if (usage.equals("java-runtime")) {
                if (suffix.equals("core")) expected.add("com.github.javaparser:javaparser-core");
                else expected.addAll(Set.of("com.diffplug.spotless:spotless-lib", group + ":prince-of-space-core"));
            }
            require(ids.equals(expected), "Unexpected " + usage + " dependencies in " + module + " " + ids);
        }
    }

    private void verifyCli(Path jar) {
        Path java = Path.of(System.getProperty("java.home"), "bin", "java");
        var stdout = new ByteArrayOutputStream();
        var result = getExecOperations().exec(spec -> {
            spec.commandLine(java, "-jar", jar, "--stdin");
            spec.setStandardInput(new ByteArrayInputStream(INPUT.getBytes(StandardCharsets.UTF_8)));
            spec.setStandardOutput(stdout);
            spec.setIgnoreExitValue(true);
        });
        String output = stdout.toString(StandardCharsets.UTF_8);
        require(result.getExitValue() == 0 && output.contains("int x = 1;"), "Unexpected output from " + jar + " " + output);
    }

    private static URL[] classpath(FileCollection files) throws Exception {
        var urls = new ArrayList<URL>();
        for (File file : files) {
            urls.add(file.toURI().toURL());
        }
        return urls.toArray(URL[]::new);
    }

    private static void verifyRuntime(URL[] classpath, String packageName, boolean withSpotless) throws Exception {
        try (var loader = new URLClassLoader(classpath, ClassLoader.getPlatformClassLoader())) {
            var config = loader.loadClass(packageName + ".model.FormatterConfig");
            var options = config.getMethod("defaults").invoke(null);
            var formatter = loader.loadClass(packageName + ".Formatter");
            var instance = formatter.getConstructor(config).newInstance(options);
            String output = (String) formatter.getMethod("format", String.class).invoke(instance, INPUT);
            require(output.contains("int x = 1;"), "Unexpected formatter output for " + packageName + " " + output);
            if (withSpotless) {
                var adapter = loader.loadClass(packageName + ".spotless.PrinceOfSpaceStep");
                var factory = adapter.getMethod("create", config);
                var format = factory.getReturnType().getMethod("format", String.class, File.class);
                try (var step = (AutoCloseable) factory.invoke(null, options)) {
                    Object actual = format.invoke(step, INPUT, new File("Example.java"));
                    require(output.equals(actual), "Unexpected Spotless output for " + packageName + " " + actual);
                }
            }
        }
    }

    private void verifyMaven(Path scratch, Path repository, String group, String version) throws Exception {
        Path localRepository = scratch.resolve("maven-local");
        var result = getExecOperations().exec(spec -> {
            spec.workingDir(scratch.toFile());
            spec.commandLine("mvn", "--batch-mode", "--no-transfer-progress",
                "-Dmaven.repo.local=" + localRepository, "org.apache.maven.plugins:maven-dependency-plugin:3.8.1:get",
                "-Dartifact=" + group + ":prince-of-space-spotless:" + version,
                "-DremoteRepositories=staged::default::" + repository.toUri());
            spec.setIgnoreExitValue(true);
        });
        require(result.getExitValue() == 0, "Maven resolution failed for " + group);
        for (String artifact : List.of("prince-of-space-core", "prince-of-space-spotless")) {
            String path = group.replace('.', '/') + "/" + artifact + "/" + version + "/" + artifact + "-" + version + ".jar";
            Path resolved = localRepository.resolve(path);
            require(Files.isRegularFile(resolved) && Files.mismatch(resolved, repository.resolve(path)) == -1,
                "Maven did not retrieve the staged artifact " + path);
        }
    }

    private static void verifyJarEntry(Path file, String entry) throws Exception {
        try (var jar = new JarFile(file.toFile())) {
            require(jar.getEntry(entry) != null, "Missing " + entry + " in " + file);
        }
    }

    private static String pomText(Element parent, String tag) {
        return parent.getElementsByTagName(tag).item(0).getTextContent();
    }

    private static byte[] zipBytes(ZipFile zip, String path) throws Exception {
        var entry = zip.getEntry(path);
        require(entry != null, "Missing " + path + " in " + zip.getName());
        try (var input = zip.getInputStream(entry)) {
            return input.readAllBytes();
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
