package com.apphouse.auth.api.mapper;

import com.apphouse.auth.api.dto.GroupResponse;
import com.apphouse.auth.api.dto.MeResponse;
import com.apphouse.auth.domain.model.CurrentUser;
import org.springframework.stereotype.Component;

/**
 * Traduce el modelo de dominio {@link CurrentUser} al DTO público {@link MeResponse}.
 */
@Component
public class AuthResponseMapper {

    public MeResponse toResponse(CurrentUser user) {
        GroupResponse group = user.groupId() != null && user.groupName() != null
                ? new GroupResponse(user.groupId(), user.groupName(), user.groupVersion())
                : null;
        return new MeResponse(user.email(), user.firstName(), user.lastName(), group, user.version());
    }
}
