package com.ats.auth.service;

import com.ats.auth.entity.UserAccount;
import com.ats.common.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CurrentUserService {

    private final AuthService authService;

    public Optional<UserAccount> find(Authentication authentication) {
        return authService.syncAuthenticatedUser(authentication);
    }

    public UserAccount require(Authentication authentication) {
        return find(authentication)
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in first."));
    }

    public static boolean isAdmin(UserAccount user) {
        return user != null && "ADMIN".equalsIgnoreCase(user.getRole());
    }

    public static String label(UserAccount user) {
        return user.getEmail() != null ? user.getEmail() : user.getDisplayName();
    }
}
