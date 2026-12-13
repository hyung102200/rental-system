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
