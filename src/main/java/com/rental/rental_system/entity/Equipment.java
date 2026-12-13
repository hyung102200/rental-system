package com.rental.rental_system.entity;

import com.rental.rental_system.entity.enums.EquipmentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 備品（実物1台 = 1行）。
 * status は物理的な状態のみ。貸出中かどうかは rental から判定する。
 * 削除は論理削除（deleted_at に日時を入れる）で、貸出履歴を残す。
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "equipment")
public class Equipment extends BaseEntity {

    /** 備品ID */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** カテゴリ（必要になった時だけ読み込む） */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    /** 管理番号（例：PC-001）。削除後も再利用しない */
    @Column(name = "management_no", nullable = false, unique = true, length = 30)
    private String managementNo;

    /** 備品名 */
    @Column(name = "name", nullable = false, length = 100)
    private String name;

    /** 説明・備考 */
    @Column(name = "description", length = 500)
    private String description;

    /** 備品状態（AVAILABLE:利用可能 / MAINTENANCE:修理中） */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private EquipmentStatus status;

    /** 削除日時（論理削除、null = 未削除） */
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Builder
    private Equipment(Category category, String managementNo, String name,
                      String description, EquipmentStatus status) {
        this.category = category;
        this.managementNo = managementNo;
        this.name = name;
        this.description = description;
        this.status = (status != null) ? status : EquipmentStatus.AVAILABLE;
    }

    /**
     * 備品情報を更新する（管理者の編集画面用）。
     * 管理番号は変更不可。
     */
    public void update(Category category, String name, String description, EquipmentStatus status) {
        if (isDeleted()) {
            throw new IllegalStateException("削除済みの備品は編集できません。");
        }
        this.category = category;
        this.name = name;
        this.description = description;
        this.status = status;
    }

    /**
     * 備品として貸出申請を受け付けられる状態か。
     * 未削除 かつ 利用可能 であること（期間の重複は rental 側でチェックする）。
     */
    public boolean isRentable() {
        return !isDeleted() && this.status == EquipmentStatus.AVAILABLE;
    }

    /** 論理削除されているか */
    public boolean isDeleted() {
        return this.deletedAt != null;
    }

    /** 論理削除する（deleted_at に現在日時を設定） */
    public void delete() {
        if (isDeleted()) {
            throw new IllegalStateException("この備品は既に削除されています。");
        }
        this.deletedAt = LocalDateTime.now();
    }
}
