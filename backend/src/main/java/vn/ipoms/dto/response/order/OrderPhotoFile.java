package vn.ipoms.dto.response.order;

import org.springframework.core.io.Resource;

/**
 * File of one order photo, for the download endpoint: the stored file plus the name and
 * type to send in Content-Disposition / Content-Type.
 */
public record OrderPhotoFile(Resource resource, String fileName, String mimeType) {
}
