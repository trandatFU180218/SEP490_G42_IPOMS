package vn.ipoms.infrastructure.storage;

import org.springframework.core.io.Resource;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

/**
 * Stores uploaded files and returns a relative path (e.g. "prescriptions/2b1f...e9.pdf") to save in the database.
 * Where the files go is a {@link FileStore}, chosen by app.storage.type ({@link FileStorageConfig}): the local disk
 * under app.storage.upload-dir (default) or Cloudinary (deploy on Render). The path format is the same for both.
 */
public class FileStorageService {

    private final FileStore store;

    /** Local disk under the given directory (tests and the default configuration). */
    public FileStorageService(String uploadDir) {
        this(new LocalFileStore(uploadDir));
    }

    public FileStorageService(FileStore store) {
        this.store = store;
    }

    public String store(MultipartFile file, String subDir) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
        String extension = StringUtils.getFilenameExtension(file.getOriginalFilename());
        String fileName = UUID.randomUUID() + (extension == null ? "" : "." + extension.toLowerCase());
        String key = checkedKey(subDir + "/" + fileName);
        try (InputStream in = file.getInputStream()) {
            store.write(key, in, file.getSize(), file.getContentType());
        } catch (IOException exception) {
            throw new AppException(ErrorCode.FILE_STORAGE_ERROR, exception);
        }
        return key;
    }

    public Resource load(String relativePath) {
        try {
            return store.read(checkedKey(relativePath));
        } catch (IOException exception) {
            throw new AppException(ErrorCode.FILE_STORAGE_ERROR, exception);
        }
    }

    public void delete(String relativePath) {
        try {
            store.delete(checkedKey(relativePath));
        } catch (IOException exception) {
            throw new AppException(ErrorCode.FILE_STORAGE_ERROR, exception);
        }
    }

    /**
     * Normalised relative key ("a/b/c.jpg"); rejects an absolute path or one that climbs out with "..", for every store.
     */
    static String checkedKey(String relativePath) {
        if (relativePath == null) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
        String key = StringUtils.cleanPath(relativePath.replace('\\', '/')).replaceAll("/{2,}", "/");
        if (key.isBlank() || key.startsWith("/") || key.matches("^[A-Za-z]:.*") || key.equals("..") || key.startsWith("../")
                || key.contains("/../")) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
        return key;
    }
}
