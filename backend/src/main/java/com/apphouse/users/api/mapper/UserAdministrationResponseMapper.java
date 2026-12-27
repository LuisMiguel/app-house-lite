package com.apphouse.users.api.mapper;

import com.apphouse.users.api.dto.PendingCountResponse;
import com.apphouse.users.api.dto.UserDetailResponse;
import com.apphouse.users.api.dto.UserModuleResponse;
import com.apphouse.users.api.dto.UserPageResponse;
import com.apphouse.users.api.dto.UserResponse;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserDetail;
import com.apphouse.users.domain.model.UserModuleEntry;
import com.apphouse.users.domain.model.UserPage;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Traduce modelos de dominio de administración de usuarios a DTOs públicos.
 */
@Component
public class UserAdministrationResponseMapper {

    public UserResponse toUserResponse(User user) {
        return new UserResponse(
                user.id(),
                user.email(),
                user.firstName(),
                user.lastName(),
                user.status(),
                user.groupId(),
                user.createdAt(),
                user.approvedAt(),
                user.lastAccessAt(),
                user.version());
    }

    public UserModuleResponse toModuleResponse(UserModuleEntry module) {
        return new UserModuleResponse(module.code(), module.name(), module.role());
    }

    public UserDetailResponse toDetailResponse(UserDetail detail) {
        List<UserModuleResponse> modules = detail.modules().stream()
                .map(this::toModuleResponse)
                .toList();
        User user = detail.user();
        return new UserDetailResponse(
                user.id(),
                user.email(),
                user.firstName(),
                user.lastName(),
                user.status(),
                user.groupId(),
                user.createdAt(),
                user.approvedAt(),
                user.lastAccessAt(),
                user.version(),
                modules);
    }

    public UserPageResponse toPageResponse(UserPage page) {
        List<UserResponse> content = page.content().stream()
                .map(this::toUserResponse)
                .toList();
        return new UserPageResponse(
                content,
                page.page(),
                page.size(),
                page.totalElements(),
                page.totalPages());
    }

    public PendingCountResponse toPendingCountResponse(long count) {
        return new PendingCountResponse(count);
    }
}
