package vn.ipoms.infrastructure.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * Stores uploaded files on the local disk under app.storage.upload-dir and returns
 * a relative path (e.g. "prescriptions/2b1f...e9.pdf") to save in the database.
 */
@Service
public class FileStorageService {

    private final Path rootDir;

    public FileStorageService(@Value("${app.storage.upload-dir}") String uploadDir) {
        this.rootDir = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    public String store(MultipartFile file, String subDir) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
        String extension = StringUtils.getFilenameExtension(file.getOriginalFilename());
        String fileName = UUID.randomUUID() + (extension == null ? "" : "." + extension.toLowerCase());
        Path target = resolveSafely(Path.of(subDir, fileName).toString());
        try (InputStream in = file.getInputStream()) {
            Files.createDirectories(target.getParent());
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw new AppException(ErrorCode.FILE_STORAGE_ERROR, exception);
        }
        return rootDir.relativize(target).toString().replace('\\', '/');
    }

    public Resource load(String relativePath) {
        Path file = resolveSafely(relativePath);
        try {
            Resource resource = new UrlResource(file.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new ResourceNotFoundException();
            }
            return resource;
        } catch (MalformedURLException e) {
            throw new AppException(ErrorCode.FILE_STORAGE_ERROR, e);
        }
    }

    public void delete(String relativePath) {
        try {
            Files.deleteIfExists(resolveSafely(relativePath));
        } catch (IOException e) {
            throw new AppException(ErrorCode.FILE_STORAGE_ERROR, e);
        }
    }

    /** Rejects paths such as "../../etc/passwd" that escape the upload directory. */
    private Path resolveSafely(String relativePath) {
        Path resolved = rootDir.resolve(relativePath).normalize();
        if (!resolved.startsWith(rootDir)) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
        return resolved;
    }
}
