package vn.ipoms.service.account;

import vn.ipoms.entity.account.User;

public interface UserService {

    /** Throws RESOURCE_NOT_FOUND when the user does not exist. */
    User getUser(Long userId);
}
