package vn.ipoms.service.account;

import vn.ipoms.dto.request.account.UpdateSystemParameterRequest;
import vn.ipoms.dto.response.account.SystemParameterResponse;

import java.util.List;

public interface SystemParameterService {

    List<SystemParameterResponse> getParameters();

    SystemParameterResponse getParameter(String key);

    SystemParameterResponse updateParameter(String key, UpdateSystemParameterRequest request);
}
