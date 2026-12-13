# JPA Entity (社内備品貸出システム)

- 대상: Spring Boot 4.2.0 / Hibernate 7.4.15 / Java 21 / MySQL 8.0.19 (8.0.46에서도 확인)
- 검증: `schema.sql`·`data.sql`을 넣은 MySQL에서 `ddl-auto=validate`로 기동 + 상태 전이 테스트 3개 통과 (`src/test/.../EntityMappingTest.java`)
- `users.enabled`를 일부러 VARCHAR로 바꾸면 validate가 실패하는 것도 확인 (검증이 실제로 동작함)

## 직접 확인하는 방법

1. MySQL 8.0.19에 `erd/schema.sql` → `erd/data.sql` 순서로 실행
2. `application.properties`에 `spring.jpa.hibernate.ddl-auto=validate`와 DB 접속 정보를 넣고 서버 기동 (`./gradlew bootRun` 또는 `mvn spring-boot:run`, IDE에서 main 실행도 가능)
3. 로그에 `Database version: 8.0.19`와 `Started RentalSystemApplication`이 나오면 통과. 매핑이 틀리면 `Schema validation: wrong column type ...`로 기동이 멈춤
4. (선택) `src/test/java/com/rental/rental_system/entity/EntityMappingTest.java`를 프로젝트에 복사해 테스트 실행. 실제 DB에 대해 @Transactional로 돌고 끝나면 롤백됨

## 설계 이유 (면접용)

1. **@Setter 금지**: 아무 곳에서나 값을 바꿀 수 있으면 상태가 언제 왜 바뀌었는지 추적이 어렵습니다. 생성은 @Builder, 변경은 의도가 드러나는 메서드(approve, cancel 등)로만 하게 해서 불변식을 지킵니다. 기본 생성자도 PROTECTED로 막아 JPA만 쓰게 했습니다.

2. **LAZY**: @ManyToOne의 기본값 EAGER는 목록 조회 시 연관 엔티티를 매번 함께 읽어 N+1과 불필요한 JOIN을 일으킵니다. 기본을 LAZY로 두고, 필요한 화면에서만 fetch join으로 가져오게 해서 쿼리를 예측 가능하게 했습니다.

3. **상태 변경을 Entity에**: '申請中만 승인 가능' 같은 규칙을 Service마다 쓰면 중복되고 빠뜨리기 쉽습니다. 상태를 가진 Entity가 직접 전이를 검사하면 규칙이 한 곳에 모이고, DB 없이 단위 테스트할 수 있습니다.

## 파일별 코드

### `src/main/java/com/rental/rental_system/entity/BaseEntity.java`

```java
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
```

### `src/main/java/com/rental/rental_system/entity/enums/Role.java`

```java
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
```

### `src/main/java/com/rental/rental_system/entity/enums/EquipmentStatus.java`

```java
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
```

### `src/main/java/com/rental/rental_system/entity/enums/RentalStatus.java`

```java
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
```

### `src/main/java/com/rental/rental_system/entity/User.java`

```java
package com.rental.rental_system.entity;

import com.rental.rental_system.entity.enums.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * ユーザー（社員・管理者）。
 * MySQLの予約語 USER と衝突しないよう、テーブル名は複数形の users。
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "users")
public class User extends BaseEntity {

    /** ユーザーID */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 社員番号（ログインID） */
    @Column(name = "employee_no", nullable = false, unique = true, length = 20)
    private String employeeNo;

    /** パスワード（BCryptハッシュ） */
    @Column(name = "password", nullable = false, length = 255)
    private String password;

    /** 氏名 */
    @Column(name = "name", nullable = false, length = 50)
    private String name;

    /** メールアドレス */
    @Column(name = "email", nullable = false, unique = true, length = 255)
    private String email;

    /** 所属部署 */
    @Column(name = "department", length = 100)
    private String department;

    /** 権限（USER:社員 / ADMIN:管理者） */
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private Role role;

    /**
     * 有効フラグ（退職者は false）。
     * DB上は BOOLEAN = TINYINT(1)。MySQL Connector/J は TINYINT(1) を BIT として返すため
     * （tinyInt1isBit=true が既定）、boolean のままで ddl-auto=validate を通過する。
     * ※ 接続URLで tinyInt1isBit=false にする場合は @JdbcTypeCode(SqlTypes.TINYINT) が必要。
     */
    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Builder
    private User(String employeeNo, String password, String name, String email,
                 String department, Role role) {
        this.employeeNo = employeeNo;
        this.password = password;
        this.name = name;
        this.email = email;
        this.department = department;
        this.role = (role != null) ? role : Role.USER;
        this.enabled = true;
    }

    /** 管理者かどうか */
    public boolean isAdmin() {
        return this.role == Role.ADMIN;
    }
}
```

### `src/main/java/com/rental/rental_system/entity/Category.java`

```java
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
```

### `src/main/java/com/rental/rental_system/entity/Equipment.java`

```java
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
```

### `src/main/java/com/rental/rental_system/entity/Rental.java`

```java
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
```
