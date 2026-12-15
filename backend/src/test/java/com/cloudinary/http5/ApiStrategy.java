package com.cloudinary.http5;

import com.cloudinary.Api;
import com.cloudinary.api.ApiResponse;
import com.cloudinary.strategies.AbstractApiStrategy;

import java.util.Map;

/** Test-only stand-in for the SDK's HTTP API client; see {@link UploaderStrategy}. Never called. */
@SuppressWarnings("rawtypes")
public class ApiStrategy extends AbstractApiStrategy {

    @Override
    public ApiResponse callApi(Api.HttpMethod method, String apiUrl, Map<String, ? extends Object> params, Map options,
            String contentType) {
        throw new UnsupportedOperationException("test stub");
    }

    @Override
    public ApiResponse callAccountApi(Api.HttpMethod method, String apiUrl, Map<String, ? extends Object> params, Map options,
            String contentType) {
        throw new UnsupportedOperationException("test stub");
    }
}
