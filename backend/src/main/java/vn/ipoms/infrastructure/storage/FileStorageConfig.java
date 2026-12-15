package vn.ipoms.infrastructure.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Locale;

/**
 * Picks where uploaded files are kept: app.storage.type = local (default; disk under app.storage.upload-dir) or
 * cloudinary (CLOUDINARY_URL, folder app.storage.cloudinary.folder). See docs/deploy-render-aiven.md.
 */
@Configuration
public class FileStorageConfig {

    @Bean
    public FileStorageService fileStorageService(
            @Value("${app.storage.type:local}") String type,
            @Value("${app.storage.upload-dir}") String uploadDir,
            @Value("${app.storage.cloudinary.url:}") String cloudinaryUrl,
            @Value("${app.storage.cloudinary.folder:ipoms}") String cloudinaryFolder) {
        return switch (type.trim().toLowerCase(Locale.ROOT)) {
            case "local" -> new FileStorageService(new LocalFileStore(uploadDir));
            case "cloudinary" -> new FileStorageService(new CloudinaryFileStore(cloudinaryUrl, cloudinaryFolder));
            default -> throw new IllegalStateException("app.storage.type must be local or cloudinary, not " + type);
        };
    }
}
