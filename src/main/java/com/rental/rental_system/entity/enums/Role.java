package com.rental.rental_system.entity.enums;

import lombok.Getter;

/**
 * ユーザー権限。
 * DBには name()（USER / ADMIN）をそのまま保存する。
 */
@Getter
public enum Role {
    USER("社員"),
    ADMIN("管理者");

    /** 画面表示用の名称 */
    private final String displayName;

    Role(String displayName) {
        this.displayName = displayName;
    }

    /** Spring Security用の権限名（例：ROLE_ADMIN） */
    public String getAuthority() {
        return "ROLE_" + name();
    }
}