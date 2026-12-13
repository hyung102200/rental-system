package com.rental.rental_system.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * 全エンティティ共通の作成日時・更新日時を持つ基底クラス。
 * テーブルとしては存在せず、各エンティティのカラムとして継承される。
 */
@Getter
@MappedSuperclass
public abstract class BaseEntity {

    /** 作成日時（INSERT時に自動設定、以降は更新しない） */
    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** 更新日時（INSERT・UPDATE時に自動設定） */
    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}