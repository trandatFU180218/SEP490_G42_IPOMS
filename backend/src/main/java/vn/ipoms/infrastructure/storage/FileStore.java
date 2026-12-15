package vn.ipoms.infrastructure.storage;

import org.springframework.core.io.Resource;

import java.io.IOException;
import java.io.InputStream;

/**
 * Where uploaded files are kept. The key is the relative path saved in the database (e.g. "defects/12/2b1f...e9.jpg"),
 * already checked by {@link FileStorageService}; every implementation keeps the same key format, so a database can move
 * between stores by copying the files under the same keys.
 */
public interface FileStore {

    /** Saves the content under the key. */
    void write(String key, InputStream content, long size, String contentType) throws IOException;

    /** Content of the key; {@link vn.ipoms.exception.ResourceNotFoundException} when there is none. */
    Resource read(String key) throws IOException;

    /** Removes the key; no error when it does not exist. */
    void delete(String key) throws IOException;
}
