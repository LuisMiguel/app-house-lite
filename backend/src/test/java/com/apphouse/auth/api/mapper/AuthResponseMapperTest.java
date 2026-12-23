package com.apphouse.auth.api.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.auth.api.dto.GroupResponse;
import com.apphouse.auth.api.dto.MeResponse;
import com.apphouse.auth.domain.model.CurrentUser;
import org.junit.jupiter.api.Test;

class AuthResponseMapperTest {

    private final AuthResponseMapper mapper = new AuthResponseMapper();

    @Test
    void mapsCurrentUserWithGroup() {
        MeResponse response = mapper.toResponse(
                new CurrentUser("ada@gmail.com", "Ada", "Lovelace", 3L, "Root", 2, 5));

        assertThat(response).isEqualTo(new MeResponse(
                "ada@gmail.com", "Ada", "Lovelace", new GroupResponse(3L, "Root", 5), 2));
    }

    @Test
    void mapsMissingGroupToNull() {
        assertThat(mapper.toResponse(new CurrentUser("ada@gmail.com", "Ada", "Lovelace", null, null))
                .group()).isNull();
        assertThat(mapper.toResponse(new CurrentUser("ada@gmail.com", "Ada", "Lovelace", 3L, null))
                .group()).isNull();
        assertThat(mapper.toResponse(new CurrentUser("ada@gmail.com", "Ada", "Lovelace", null, "Root"))
                .group()).isNull();
    }
}
