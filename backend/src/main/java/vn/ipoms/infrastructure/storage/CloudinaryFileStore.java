package vn.ipoms.infrastructure.storage;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import vn.ipoms.exception.ResourceNotFoundException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Files on Cloudinary (deploy on Render, whose free disk is wiped on every restart). Every file is uploaded as a
 * <b>raw</b> asset with delivery type <b>authenticated</b>: no public URL, PDF and images alike (the free plan blocks
 * PDF delivery of image assets), the content kept byte for byte. The backend still checks the role and data scope and
 * streams the file itself, so the API and the frontend do not change.
 * <p>
 * public_id = folder + "/" + key, the extension included (raw assets keep it), so the files of a disk store can be
 * uploaded under the same keys. Calls the Cloudinary REST API with the JDK HTTP client and signs them as the official
 * SDK does (SHA-1; FileStorageServiceTest compares both signatures with cloudinary-core), so no Cloudinary library or
 * extra HTTP library is needed at run time.
 */
public class CloudinaryFileStore implements FileStore {

    private static final String RESOURCE_TYPE = "raw";
    private static final String DELIVERY_TYPE = "authenticated";

    private final String cloudName;
    private final String apiKey;
    private final String apiSecret;
    private final String folder;
    private final HttpClient http;

    /** @param cloudinaryUrl cloudinary://API_KEY:API_SECRET@CLOUD_NAME (Cloudinary dashboard, "API environment variable") */
    public CloudinaryFileStore(String cloudinaryUrl, String folder) {
        if (cloudinaryUrl == null || cloudinaryUrl.isBlank()) {
            throw new IllegalStateException("app.storage.type=cloudinary needs CLOUDINARY_URL");
        }
        URI uri = URI.create(cloudinaryUrl.trim());
        String userInfo = uri.getRawUserInfo();
        int colon = userInfo == null ? -1 : userInfo.indexOf(':');
        if (!"cloudinary".equals(uri.getScheme()) || uri.getHost() == null || colon <= 0 || colon == userInfo.length() - 1) {
            throw new IllegalStateException("CLOUDINARY_URL must look like cloudinary://API_KEY:API_SECRET@CLOUD_NAME");
        }
        this.cloudName = uri.getHost();
        this.apiKey = decode(userInfo.substring(0, colon));
        this.apiSecret = decode(userInfo.substring(colon + 1));
        this.folder = folder == null ? "" : folder.trim().replaceAll("^/+|/+$", "");
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    @Override
    public void write(String key, InputStream content, long size, String contentType) throws IOException {
        Map<String, String> params = signedParams(Map.of("public_id", publicId(key), "type", DELIVERY_TYPE, "overwrite", "true"));
        String boundary = "----ipoms" + UUID.randomUUID();
        ByteArrayOutputStream body = new ByteArrayOutputStream(size > 0 && size < Integer.MAX_VALUE - 4096 ? (int) size + 4096 : 8192);
        for (Map.Entry<String, String> param : params.entrySet()) {
            body.writeBytes(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + param.getKey() + "\"\r\n\r\n"
                    + param.getValue() + "\r\n").getBytes(StandardCharsets.UTF_8));
        }
        String fileName = key.substring(key.lastIndexOf('/') + 1);
        body.writeBytes(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + fileName
                + "\"\r\nContent-Type: " + (contentType == null ? "application/octet-stream" : contentType) + "\r\n\r\n")
                .getBytes(StandardCharsets.UTF_8));
        content.transferTo(body);
        body.writeBytes(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder(apiUrl("upload"))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build();
        HttpResponse<String> response = send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() / 100 != 2) {
            throw new IOException("Cloudinary upload failed (" + response.statusCode() + "): " + response.body());
        }
    }

    @Override
    public Resource read(String key) throws IOException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(deliveryUrl(key))).timeout(Duration.ofSeconds(60)).GET().build();
        HttpResponse<byte[]> response = send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() == 404) {
            throw new ResourceNotFoundException();
        }
        if (response.statusCode() / 100 != 2) {
            throw new IOException("Cloudinary download failed (" + response.statusCode() + ")");
        }
        return new ByteArrayResource(response.body());
    }

    @Override
    public void delete(String key) throws IOException {
        Map<String, String> params = signedParams(Map.of("public_id", publicId(key), "type", DELIVERY_TYPE, "invalidate", "true"));
        String form = params.entrySet().stream()
                .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        HttpRequest request = HttpRequest.newBuilder(apiUrl("destroy"))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        HttpResponse<String> response = send(request, HttpResponse.BodyHandlers.ofString());
        // {"result":"not found"} comes with 200: deleting a missing key is not an error.
        if (response.statusCode() / 100 != 2) {
            throw new IOException("Cloudinary delete failed (" + response.statusCode() + "): " + response.body());
        }
    }

    String publicId(String key) {
        return folder.isEmpty() ? key : folder + "/" + key;
    }

    /**
     * Signed delivery URL of an authenticated raw asset: s--SIGNATURE-- where SIGNATURE = the first 8 characters of the
     * URL-safe Base64 SHA-1 of (URL-encoded public_id + api_secret), as the SDK signs it. Only the backend fetches it; it
     * never reaches a browser.
     */
    String deliveryUrl(String key) {
        String path = encodePath(publicId(key));
        String signature = Base64.getUrlEncoder().encodeToString(sha1(path + apiSecret)).substring(0, 8);
        return "https://res.cloudinary.com/" + cloudName + "/" + RESOURCE_TYPE + "/" + DELIVERY_TYPE + "/s--" + signature + "--/" + path;
    }

    /**
     * API signature (signature version 2): parameters sorted by name, "name=value" joined by "&" ("&" inside a value
     * escaped as %26), the API secret appended, SHA-1 in lower-case hex. Empty values are left out.
     */
    String apiSignature(Map<String, String> params) {
        String toSign = new TreeMap<>(params).entrySet().stream()
                .filter(e -> e.getValue() != null && !e.getValue().isEmpty())
                .map(e -> e.getKey() + "=" + e.getValue().replace("&", "%26"))
                .collect(Collectors.joining("&"));
        return HexFormat.of().formatHex(sha1(toSign + apiSecret));
    }

    private Map<String, String> signedParams(Map<String, String> params) {
        Map<String, String> all = new LinkedHashMap<>(new TreeMap<>(params));
        all.put("timestamp", String.valueOf(Instant.now().getEpochSecond()));
        all.put("signature", apiSignature(all));
        all.put("api_key", apiKey);
        return all;
    }

    private URI apiUrl(String action) {
        return URI.create("https://api.cloudinary.com/v1_1/" + cloudName + "/" + RESOURCE_TYPE + "/" + action);
    }

    private static String encodePath(String path) {
        StringBuilder out = new StringBuilder();
        for (String segment : path.split("/", -1)) {
            if (!out.isEmpty()) {
                out.append('/');
            }
            out.append(URLEncoder.encode(segment, StandardCharsets.UTF_8).replace("+", "%20"));
        }
        return out.toString();
    }

    private static byte[] sha1(String text) {
        try {
            return MessageDigest.getInstance("SHA-1").digest(text.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static String decode(String text) {
        return java.net.URLDecoder.decode(text, StandardCharsets.UTF_8);
    }

    private <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> handler) throws IOException {
        try {
            return http.send(request, handler);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while calling Cloudinary", exception);
        }
    }
}
