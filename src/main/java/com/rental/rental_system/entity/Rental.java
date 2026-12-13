package com.rental.rental_system.entity;

import com.rental.rental_system.entity.enums.RentalStatus;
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

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 貸出（申請〜返却までの1件 = 1行）。
 * 状態は必ずこのクラスのメソッド経由で変更し、不正な遷移は IllegalStateException で防ぐ。
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "rental")
public class Rental extends BaseEntity {

    /** 貸出ID */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 対象の備品 */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    /** 申請者 */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** 貸出開始日 */
    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    /** 返却予定日 */
    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    /** 利用目的 */
    @Column(name = "purpose", nullable = false, length = 500)
    private String purpose;

    /** 貸出状態 */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private RentalStatus status;

    /** 却下理由 */
    @Column(name = "reject_reason", length = 500)
    private String rejectReason;

    /** 承認・却下した管理者 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "processed_by")
    private User processedBy;

    /** 承認・却下日時 */
    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    /** 貸出（受け渡し）日時 */
    @Column(name = "rented_at")
    private LocalDateTime rentedAt;

    /** 返却日時（実績） */
    @Column(name = "returned_at")
    private LocalDateTime returnedAt;

    /**
     * 貸出申請を作成する。状態は必ず REQUESTED から始まる。
     */
    @Builder
    private Rental(Equipment equipment, User user, LocalDate startDate,
                   LocalDate dueDate, String purpose) {
        if (startDate == null || dueDate == null || startDate.isAfter(dueDate)) {
            throw new IllegalArgumentException("返却予定日は貸出開始日以降の日付を指定してください。");
        }
        this.equipment = equipment;
        this.user = user;
        this.startDate = startDate;
        this.dueDate = dueDate;
        this.purpose = purpose;
        this.status = RentalStatus.REQUESTED;
    }

    /** 承認する（REQUESTED → APPROVED） */
    public void approve(User admin) {
        validateAdmin(admin);
        if (this.status != RentalStatus.REQUESTED) {
            throw new IllegalStateException("申請中の貸出のみ承認できます。（現在の状態：" + status.getDisplayName() + "）");
        }
        this.status = RentalStatus.APPROVED;
        this.processedBy = admin;
        this.processedAt = LocalDateTime.now();
    }

    /** 却下する（REQUESTED → REJECTED）。却下理由は必須 */
    public void reject(User admin, String reason) {
        validateAdmin(admin);
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("却下理由を入力してください。");
        }
        if (this.status != RentalStatus.REQUESTED) {
            throw new IllegalStateException("申請中の貸出のみ却下できます。（現在の状態：" + status.getDisplayName() + "）");
        }
        this.status = RentalStatus.REJECTED;
        this.rejectReason = reason;
        this.processedBy = admin;
        this.processedAt = LocalDateTime.now();
    }

    /** 取り消す（REQUESTED / APPROVED → CANCELED）。本人確認は Service 側で行う */
    public void cancel() {
        if (this.status != RentalStatus.REQUESTED && this.status != RentalStatus.APPROVED) {
            throw new IllegalStateException("申請中または承認済みの貸出のみ取り消せます。（現在の状態：" + status.getDisplayName() + "）");
        }
        this.status = RentalStatus.CANCELED;
    }

    /** 貸出処理をする（APPROVED → RENTED）。管理者が実物を渡した時に呼ぶ */
    public void rent() {
        if (this.status != RentalStatus.APPROVED) {
            throw new IllegalStateException("承認済みの貸出のみ貸出処理できます。（現在の状態：" + status.getDisplayName() + "）");
        }
        this.status = RentalStatus.RENTED;
        this.rentedAt = LocalDateTime.now();
    }

    /** 返却処理をする（RENTED → RETURNED） */
    public void returnEquipment() {
        if (this.status != RentalStatus.RENTED) {
            throw new IllegalStateException("貸出中の備品のみ返却処理できます。（現在の状態：" + status.getDisplayName() + "）");
        }
        this.status = RentalStatus.RETURNED;
        this.returnedAt = LocalDateTime.now();
    }

    /** 延滞しているか（貸出中 かつ 返却予定日が今日より前） */
    public boolean isOverdue() {
        return this.status == RentalStatus.RENTED && this.dueDate.isBefore(LocalDate.now());
    }

    /** 承認・却下は管理者のみ可能 */
    private void validateAdmin(User admin) {
        if (admin == null || !admin.isAdmin()) {
            throw new IllegalArgumentException("承認・却下は管理者のみ実行できます。");
        }
    }
}
