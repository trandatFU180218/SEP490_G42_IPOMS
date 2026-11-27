package vn.ipoms.service.auth;

import vn.ipoms.dto.request.auth.LoginRequest;
import vn.ipoms.dto.request.auth.ChangePasswordRequest;
import vn.ipoms.dto.request.auth.PinLoginRequest;
import vn.ipoms.dto.request.auth.UpdatePersonalProfileRequest;
import vn.ipoms.dto.response.auth.AuthResponse;
import vn.ipoms.dto.response.auth.PersonalProfileResponse;

public interface AuthService {

    /** Login with user name or email + password. */
    AuthSession login(LoginRequest request);

    AuthSession refresh(String refreshToken);

    /** Station login with employee code + PIN; signs in the account linked to the employee. */
    AuthResponse loginWithPin(PinLoginRequest request);

    void changePassword(ChangePasswordRequest request);

    void logout();

    PersonalProfileResponse getPersonalProfile();

    PersonalProfileResponse updatePersonalProfile(UpdatePersonalProfileRequest request);
}
