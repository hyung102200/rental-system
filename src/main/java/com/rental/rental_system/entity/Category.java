package com.rental.rental_system.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 備品カテゴリ（ノートPC、モニターなど）。
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "category")
public class Category extends BaseEntity {

    /** カテゴリID */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** カテゴリ名 */
    @Column(name = "name", nullable = false, unique = true, length = 50)
    private String name;

    /** 表示順（昇順で表示） */
    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Builder
    private Category(String name, int sortOrder) {
        this.name = name;
        this.sortOrder = sortOrder;
    }
}
