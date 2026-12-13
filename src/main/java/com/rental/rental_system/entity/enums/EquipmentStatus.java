package com.rental.rental_system.entity.enums;

import lombok.Getter;

/**
 * 備品の物理的な状態。
 * 「貸出中」は持たない（貸出状況は rental テーブルから判定する）。
 */
@Getter
public enum EquipmentStatus {
    AVAILABLE("利用可能"),
    MAINTENANCE("修理中");

    /** 画面表示用の名称 */
    private final String displayName;

    EquipmentStatus(String displayName) {
        this.displayName = displayName;
    }
}