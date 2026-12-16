package com.smart.sport.security;

/** Nguoi dung dang dang nhap, lay bang @AuthenticationPrincipal. */
public record AuthUser(Integer userId, String role) {

    /** Nguoi cua cua hang: admin hoac nhan vien. */
    public boolean isManager() {
        return "ADMIN".equals(role) || "STAFF".equals(role);
    }
}
