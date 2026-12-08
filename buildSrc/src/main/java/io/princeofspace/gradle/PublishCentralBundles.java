package io.princeofspace.gradle;

import com.google.gson.JsonParser;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@DisableCachingByDefault(because = "Publishes artifacts to Maven Central")
public abstract class PublishCentralBundles extends DefaultTask {
    private static final String CENTRAL = "https://repo.maven.apache.org/maven2/";
    private static final String PORTAL = "https://central.sonatype.com/api/v1/publisher/";
    private static final List<String> ARTIFACTS = List.of("core", "bundled", "spotless", "cli");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getLegacyBundle();

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getSpaceFormatBundle();

    @Input
    public abstract Property<String> getReleaseVersion();

    @TaskAction
    public void publish() throws Exception {
        String version = getReleaseVersion().get();
        var legacy = new Namespace("io.github.agustafson.princeofspace", getLegacyBundle().get().getAsFile().toPath(),
            "SONATYPE_CENTRAL_TOKEN");
        var spaceFormat = new Namespace("io.github.space-format.prince-of-space", getSpaceFormatBundle().get().getAsFile().toPath(),
            "SONATYPE_CENTRAL_SPACE_FORMAT_TOKEN");

        Map<Namespace, UUID> deployments = new LinkedHashMap<>();
        for (Namespace namespace : List.of(legacy, spaceFormat)) {
            if (!alreadyPublished(namespace, version)) {
                deployments.put(namespace, null);
            }
        }
        for (var deployment : deployments.entrySet()) {
            deployment.setValue(upload(deployment.getKey()));
        }
        for (var deployment : deployments.entrySet()) {
            await(deployment.getKey(), deployment.getValue(), "VALIDATED", Duration.ofMinutes(10));
        }
        for (var deployment : deployments.entrySet()) {
            post(deployment.getKey(), "deployment/" + deployment.getValue(), BodyPublishers.noBody(), null);
        }
        for (var deployment : deployments.entrySet()) {
            await(deployment.getKey(), deployment.getValue(), "PUBLISHED", Duration.ofMinutes(20));
        }
    }

    private boolean alreadyPublished(Namespace namespace, String version) throws Exception {
        int found = 0;
        for (String suffix : ARTIFACTS) {
            String artifact = "prince-of-space-" + suffix;
            String base = CENTRAL + namespace.group().replace('.', '/') + "/" + artifact + "/" + version + "/" + artifact + "-" + version;
            boolean pom = exists(base + ".pom");
            boolean jar = exists(base + ".jar");
            if (pom != jar) {
                throw new IllegalStateException("Central has only part of " + namespace.group() + ":" + artifact + ":" + version);
            }
            if (pom) found++;
        }
        if (found == ARTIFACTS.size()) {
            getLogger().lifecycle("{}:{} is already published", namespace.group(), version);
            return true;
        }
        if (found > 0) {
            throw new IllegalStateException("Central has only " + found + " of 4 artifacts for " + namespace.group() + ":" + version);
        }
        return false;
    }

    private static boolean exists(String url) throws Exception {
        var request = request(url).method("HEAD", BodyPublishers.noBody()).build();
        var response = HTTP.send(request, BodyHandlers.discarding());
        return switch (response.statusCode()) {
            case 200 -> true;
            case 404 -> false;
            default -> throw new IllegalStateException("Central returned HTTP " + response.statusCode() + " for " + url);
        };
    }

    private UUID upload(Namespace namespace) throws Exception {
        Path bundle = namespace.bundle();
        String boundary = UUID.randomUUID().toString();
        var body = BodyPublishers.concat(
            BodyPublishers.ofString("--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"bundle\"; filename=\"" + bundle.getFileName() + "\"\r\n"
                + "Content-Type: application/octet-stream\r\n\r\n"),
            BodyPublishers.ofFile(bundle),
            BodyPublishers.ofString("\r\n--" + boundary + "--\r\n"));
        String result = post(namespace, "upload?publishingType=USER_MANAGED", body, "multipart/form-data; boundary=" + boundary).strip();
        UUID id = UUID.fromString(result);
        getLogger().lifecycle("{} deployment {}", namespace.group(), id);
        return id;
    }

    private void await(Namespace namespace, UUID deployment, String target, Duration timeout) throws Exception {
        Instant deadline = Instant.now().plus(timeout);
        String previousState = null;
        while (Instant.now().isBefore(deadline)) {
            String status = post(namespace, "status?id=" + deployment, BodyPublishers.noBody(), null);
            String state = JsonParser.parseString(status).getAsJsonObject().get("deploymentState").getAsString();
            if (!state.equals(previousState)) {
                getLogger().lifecycle("{} deployment {} is {}", namespace.group(), deployment, state);
                previousState = state;
            }
            if (state.equals(target)) return;
            if (state.equals("FAILED")) throw new IllegalStateException("Central deployment failed: " + status);
            Thread.sleep(Duration.ofSeconds(10).toMillis());
        }
        throw new IllegalStateException(namespace.group() + " deployment " + deployment + " did not reach " + target);
    }

    private static String post(Namespace namespace, String path, BodyPublisher publisher, String contentType) throws Exception {
        var builder = request(PORTAL + path).header("Authorization", "Bearer " + namespace.token()).POST(publisher);
        if (contentType != null) builder.header("Content-Type", contentType);
        HttpResponse<String> response = HTTP.send(builder.build(), BodyHandlers.ofString());
        if (response.statusCode() / 100 != 2) {
            throw new IllegalStateException(namespace.group() + " " + path + " returned HTTP " + response.statusCode());
        }
        return response.body();
    }

    private static HttpRequest.Builder request(String url) {
        return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(2));
    }

    private record Namespace(String group, Path bundle, String tokenVariable) {
        private Namespace {
            if (System.getenv().getOrDefault(tokenVariable, "").isBlank()) {
                throw new IllegalStateException("Missing " + tokenVariable);
            }
        }

        String token() {
            return System.getenv(tokenVariable).strip();
        }
    }
}
