package vn.ipoms.infrastructure.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ResourceNotFoundException;

class FileStorageServiceTest {

    @TempDir
    Path uploadDir;

    @Test
    @DisplayName("Local store: the returned key is relative, readable, then deleted")
    void localRoundTrip() throws Exception {
        FileStorageService storage = new FileStorageService(uploadDir.toString());
        String key = storage.store(new MockMultipartFile("file", "Photo.JPG", "image/jpeg", new byte[] {1, 2, 3}), "defects/7");

        assertThat(key).startsWith("defects/7/").endsWith(".jpg").doesNotContain("\\");
        assertThat(Files.readAllBytes(uploadDir.resolve(key))).containsExactly(1, 2, 3);
        assertThat(storage.load(key).getContentAsByteArray()).containsExactly(1, 2, 3);

        storage.delete(key);
        assertThat(Files.exists(uploadDir.resolve(key))).isFalse();
        assertThatThrownBy(() -> storage.load(key)).isInstanceOf(ResourceNotFoundException.class);
        storage.delete(key); // deleting a missing key is not an error
    }

    @Test
    @DisplayName("An empty file or a path that leaves the upload root is rejected for every store")
    void rejectsBadInput() {
        FileStorageService storage = new FileStorageService(uploadDir.toString());

        assertThatThrownBy(() -> storage.store(new MockMultipartFile("file", "a.jpg", "image/jpeg", new byte[0]), "x"))
                .isInstanceOf(AppException.class);
        for (String bad : new String[] {"../etc/passwd", "a/../../b", "/etc/passwd", "C:/Windows/win.ini", "..", ""}) {
            assertThatThrownBy(() -> storage.load(bad)).as(bad).isInstanceOf(AppException.class);
        }
        assertThat(FileStorageService.checkedKey("a\\b//c.jpg")).isEqualTo("a/b/c.jpg");
        assertThat(FileStorageService.checkedKey("a/./b/../c.pdf")).isEqualTo("a/c.pdf");
    }

    @Test
    @DisplayName("Cloudinary store: needs CLOUDINARY_URL; public_id = folder + key; config picks the store")
    void cloudinaryConfiguration() {
        assertThatThrownBy(() -> new CloudinaryFileStore("", "ipoms")).isInstanceOf(IllegalStateException.class);

        CloudinaryFileStore store = new CloudinaryFileStore("cloudinary://123:secret@demo-cloud", "/ipoms-staging/");
        assertThat(store.publicId("defects/7/a.jpg")).isEqualTo("ipoms-staging/defects/7/a.jpg");
        assertThat(new CloudinaryFileStore("cloudinary://123:secret@demo-cloud", "").publicId("x/a.pdf")).isEqualTo("x/a.pdf");

        assertThatThrownBy(() -> new CloudinaryFileStore("https://example.com", "x")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new CloudinaryFileStore("cloudinary://onlykey@demo", "x")).isInstanceOf(IllegalStateException.class);

        FileStorageConfig config = new FileStorageConfig();
        assertThat(config.fileStorageService("LOCAL", uploadDir.toString(), "", "ipoms")).isNotNull();
        assertThat(config.fileStorageService("cloudinary", uploadDir.toString(), "cloudinary://123:secret@demo-cloud", "ipoms"))
                .isNotNull();
        assertThatThrownBy(() -> config.fileStorageService("s3", uploadDir.toString(), "", "ipoms"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("Cloudinary store signs API requests and delivery URLs exactly as the official SDK (cloudinary-core)")
    void cloudinarySignaturesMatchTheSdk() {
        String url = "cloudinary://123456789012345:AbC-dEf_GhI@demo-cloud";
        CloudinaryFileStore store = new CloudinaryFileStore(url, "ipoms");
        com.cloudinary.Cloudinary sdk = new com.cloudinary.Cloudinary(url);

        java.util.Map<String, String> params = new java.util.TreeMap<>(java.util.Map.of(
                "public_id", "ipoms/defects/7/a b&c.jpg", "type", "authenticated", "overwrite", "true",
                "invalidate", "true", "timestamp", "1765000000"));
        assertThat(store.apiSignature(params))
                .isEqualTo(sdk.apiSignRequest(new java.util.HashMap<>(params), sdk.config.apiSecret, sdk.config.signatureVersion));

        for (String key : new String[] {"defects/7/2b1f.jpg", "payment-requests/3/x y.pdf", "a.png"}) {
            String expected = sdk.url().resourceType("raw").type("authenticated").signed(true).secure(true)
                    .generate(store.publicId(key));
            String signature = expected.replaceAll(".*/s--(.{8})--/.*", "$1");
            assertThat(store.deliveryUrl(key)).as(key)
                    .startsWith("https://res.cloudinary.com/demo-cloud/raw/authenticated/s--" + signature + "--/ipoms/");
        }
    }
}
