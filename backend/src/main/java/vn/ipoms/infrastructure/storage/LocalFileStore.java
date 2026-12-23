package vn.ipoms.infrastructure.storage;

import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Files on the local disk under app.storage.upload-dir (dev, Docker / VPS, Railway with a volume). */
public class LocalFileStore implements FileStore {

    private final Path rootDir;

    public LocalFileStore(String uploadDir) {
        this.rootDir = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    @Override
    public void write(String key, InputStream content, long size, String contentType) throws IOException {
        Path target = resolveSafely(key);
        Files.createDirectories(target.getParent());
        try {
            Files.copy(content, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw exception;
        }
    }

    @Override
    public Resource read(String key) throws IOException {
        Resource resource = new UrlResource(resolveSafely(key).toUri());
        if (!resource.exists() || !resource.isReadable()) {
            throw new ResourceNotFoundException();
        }
        return resource;
    }

    @Override
    public void delete(String key) throws IOException {
        Files.deleteIfExists(resolveSafely(key));
    }

    /** Rejects paths such as "../../etc/passwd" that escape the upload directory. */
    private Path resolveSafely(String key) {
        Path resolved = rootDir.resolve(key).normalize();
        if (!resolved.startsWith(rootDir)) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
        return resolved;
    }
}
