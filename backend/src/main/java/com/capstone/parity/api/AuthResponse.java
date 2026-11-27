package com.capstone.parity.api;

import com.capstone.parity.persistence.AppUser;

public record AuthResponse(Long id, String displayName, String email) {
    public static AuthResponse from(AppUser user) {
        return new AuthResponse(user.getId(), user.getDisplayName(), user.getEmail());
    }
}
