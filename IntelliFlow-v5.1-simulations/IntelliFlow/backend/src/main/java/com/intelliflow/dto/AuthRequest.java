package com.intelliflow.dto;

/** Used for both register (name, email, password) and login (email, password). */
public record AuthRequest(String name, String email, String password) {
}
