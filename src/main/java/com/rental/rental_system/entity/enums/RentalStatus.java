package com.rental.rental_system.entity.enums;

import lombok.Getter;

/**
 * 貸出状態。
 * 状態遷移：REQUESTED → APPROVED / REJECTED / CANCELED、APPROVED → RENTED / CANCELED、RENTED → RETURNED
 * 延滞は状態として持たず、「RENTED かつ 返却予定日 < 今日」で判定する。
 */
@Getter
public enum RentalStatus {
    REQUESTED("申請中"),
    APPROVED("承認済"),
    REJECTED("却下"),
    CANCELED("取消"),
    RENTED("貸出中"),
    RETURNED("返却済");

    /** 画面表示用の名称 */
    private final String displayName;

    RentalStatus(String displayName) {
        this.displayName = displayName;
    }

    /** 備品の期間を占有している状態か（重複チェックの対象） */
    public boolean occupiesPeriod() {
        return this == REQUESTED || this == APPROVED || this == RENTED;
    }
}
