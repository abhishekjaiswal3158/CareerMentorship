package com.ats.auth.dto;

import java.util.List;

/** What the login page needs to know. Holds nothing secret: a Google client ID is public. */
public record AuthConfigDto(String googleClientId, List<ProviderDto> providers) {

    public record ProviderDto(String id, String name) {
    }
}
