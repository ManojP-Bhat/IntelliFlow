package com.intelliflow.config;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Small helper: who is logged in for this request? */
public final class CurrentUser {

    private CurrentUser() {
    }

    /** The logged-in user's id, or null for an anonymous visitor. */
    public static Long idOrNull() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a != null && a.isAuthenticated() && a.getPrincipal() instanceof Long) {
            return (Long) a.getPrincipal();
        }
        return null;
    }

    /** The logged-in user's id; throws a 401-style error if nobody is logged in. */
    public static Long require() {
        Long id = idOrNull();
        if (id == null) throw new com.intelliflow.exception.AuthFailedException("Please log in to continue.");
        return id;
    }
}
