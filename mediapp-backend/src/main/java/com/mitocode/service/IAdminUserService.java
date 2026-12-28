package com.mitocode.service;

import com.mitocode.dto.AdminUserRequest;
import com.mitocode.dto.AdminUserResponse;

public interface IAdminUserService {

    AdminUserResponse create(AdminUserRequest request);
}
