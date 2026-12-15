package com.cloudinary.http5;

import com.cloudinary.ProgressCallback;
import com.cloudinary.strategies.AbstractUploaderStrategy;

import java.util.Map;

/**
 * Test-only stand-in for the SDK's HTTP uploader (cloudinary-http5 is not a dependency): lets cloudinary-core build a
 * Cloudinary object so FileStorageServiceTest can compare signatures. Never called.
 */
@SuppressWarnings("rawtypes")
public class UploaderStrategy extends AbstractUploaderStrategy {

    @Override
    public Map callApi(String action, Map<String, Object> params, Map options, Object file, ProgressCallback progressCallback) {
        throw new UnsupportedOperationException("test stub");
    }
}
