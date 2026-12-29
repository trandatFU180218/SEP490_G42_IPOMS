package vn.ipoms.service.order.submit;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.storage.FileStorageService;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.util.StringUtils;

/** Photos attached to an RX order at submission. Must be called inside the submit transaction. */
@Slf4j
@Component
@RequiredArgsConstructor
public class RxOrderPhotoStorage {

    private static final String PHOTO_DIR = "orders/";
    private static final int FILE_NAME_MAX = 255;

    private final FileStorageService fileStorageService;
    private final AttachmentRepository attachmentRepository;
    private final UserRepository userRepository;

    /** Null means no photo; every file must be a non-empty image, otherwise 400. */
    public List<MultipartFile> validatePhotos(List<MultipartFile> photos) {
        List<MultipartFile> files = Objects.requireNonNullElse(photos, List.of());
        if (files.stream().anyMatch(file -> file == null || file.isEmpty() || !isImage(file))) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
        return files;
    }

    /** Stores the files and their attachments; stored files are removed again if the transaction rolls back. */
    public void saveSubmittedPhotos(RxOrder order, Long userId, List<MultipartFile> photos) {
        if (photos.isEmpty()) {
            return;
        }
        List<String> storedPaths = new ArrayList<>();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_ROLLED_BACK) {
                    return;
                }
                for (String path : storedPaths) {
                    try {
                        fileStorageService.delete(path);
                    } catch (AppException exception) {
                        log.warn("Could not remove rolled-back order photo: {}", path, exception);
                    }
                }
            }
        });
        User uploader = userRepository.getReferenceById(userId);
        for (MultipartFile photo : photos) {
            String path = fileStorageService.store(photo, PHOTO_DIR + order.getId());
            storedPaths.add(path);
            attachmentRepository.save(Attachment.builder()
                    .fileUrl(path)
                    .fileName(photoName(photo))
                    .mimeType(photo.getContentType())
                    .fileSize((int) photo.getSize())
                    .rxOrder(order)
                    .uploadedBy(uploader)
                    .build());
        }
    }

    private static boolean isImage(MultipartFile file) {
        return file.getContentType() != null && file.getContentType().startsWith("image/");
    }

    /** Original file name (or "photo"), keeping the last 255 characters. */
    private static String photoName(MultipartFile file) {
        String name = Objects.requireNonNullElse(StringUtils.trimToNull(file.getOriginalFilename()), "photo");
        return name.length() > FILE_NAME_MAX ? name.substring(name.length() - FILE_NAME_MAX) : name;
    }
}
