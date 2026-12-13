-- =====================================================================
-- 社内備品貸出システム  DDL (MySQL 8.0.16 以上)
-- 文字コード: utf8mb4 / エンジン: InnoDB
-- 作成順: users → category → equipment → rental
-- =====================================================================

SET NAMES utf8mb4;

DROP TABLE IF EXISTS rental;
DROP TABLE IF EXISTS equipment;
DROP TABLE IF EXISTS category;
DROP TABLE IF EXISTS users;

-- ---------------------------------------------------------------------
-- users : ユーザー（社員・管理者）
-- ---------------------------------------------------------------------
CREATE TABLE users (
    id           BIGINT       NOT NULL AUTO_INCREMENT              COMMENT 'ユーザーID',
    employee_no  VARCHAR(20)  NOT NULL                             COMMENT '社員番号（ログインID）',
    password     VARCHAR(255) NOT NULL                             COMMENT 'パスワード（BCryptハッシュ）',
    name         VARCHAR(50)  NOT NULL                             COMMENT '氏名',
    email        VARCHAR(255) NOT NULL                             COMMENT 'メールアドレス',
    department   VARCHAR(100)     NULL                             COMMENT '所属部署',
    role         VARCHAR(20)  NOT NULL DEFAULT 'USER'              COMMENT '権限（USER:社員 / ADMIN:管理者）',
    enabled      BOOLEAN      NOT NULL DEFAULT TRUE                COMMENT '有効フラグ（退職者はFALSE）',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP   COMMENT '作成日時',
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                       ON UPDATE CURRENT_TIMESTAMP COMMENT '更新日時',
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_employee_no (employee_no),
    UNIQUE KEY uk_users_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='ユーザー';

-- ---------------------------------------------------------------------
-- category : 備品カテゴリ
-- ---------------------------------------------------------------------
CREATE TABLE category (
    id           BIGINT       NOT NULL AUTO_INCREMENT              COMMENT 'カテゴリID',
    name         VARCHAR(50)  NOT NULL                             COMMENT 'カテゴリ名',
    sort_order   INT          NOT NULL DEFAULT 0                   COMMENT '表示順',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP   COMMENT '作成日時',
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                       ON UPDATE CURRENT_TIMESTAMP COMMENT '更新日時',
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='備品カテゴリ';

-- ---------------------------------------------------------------------
-- equipment : 備品（実物1台 = 1行）
--   status は物理的な状態のみを持つ。「貸出中かどうか」は rental から判定する。
-- ---------------------------------------------------------------------
CREATE TABLE equipment (
    id             BIGINT       NOT NULL AUTO_INCREMENT              COMMENT '備品ID',
    category_id    BIGINT       NOT NULL                             COMMENT 'カテゴリID',
    management_no  VARCHAR(30)  NOT NULL                             COMMENT '管理番号（例：PC-001）',
    name           VARCHAR(100) NOT NULL                             COMMENT '備品名',
    description    VARCHAR(500)     NULL                             COMMENT '説明・備考',
    status         VARCHAR(20)  NOT NULL DEFAULT 'AVAILABLE'         COMMENT '備品状態（AVAILABLE:利用可能 / MAINTENANCE:修理中）',
    deleted_at     DATETIME         NULL                             COMMENT '削除日時（論理削除、NULL=未削除）',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP   COMMENT '作成日時',
    updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                         ON UPDATE CURRENT_TIMESTAMP COMMENT '更新日時',
    PRIMARY KEY (id),
    UNIQUE KEY uk_equipment_management_no (management_no),
    KEY idx_equipment_category_id (category_id),
    KEY idx_equipment_deleted_status (deleted_at, status),
    CONSTRAINT fk_equipment_category
        FOREIGN KEY (category_id) REFERENCES category (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='備品';

-- ---------------------------------------------------------------------
-- rental : 貸出（申請〜返却までの1件 = 1行）
-- ---------------------------------------------------------------------
CREATE TABLE rental (
    id             BIGINT       NOT NULL AUTO_INCREMENT              COMMENT '貸出ID',
    equipment_id   BIGINT       NOT NULL                             COMMENT '備品ID',
    user_id        BIGINT       NOT NULL                             COMMENT '申請者ユーザーID',
    start_date     DATE         NOT NULL                             COMMENT '貸出開始日',
    due_date       DATE         NOT NULL                             COMMENT '返却予定日',
    purpose        VARCHAR(500) NOT NULL                             COMMENT '利用目的',
    status         VARCHAR(20)  NOT NULL DEFAULT 'REQUESTED'         COMMENT '貸出状態（REQUESTED:申請中 / APPROVED:承認済 / REJECTED:却下 / CANCELED:取消 / RENTED:貸出中 / RETURNED:返却済）',
    reject_reason  VARCHAR(500)     NULL                             COMMENT '却下理由',
    processed_by   BIGINT           NULL                             COMMENT '承認・却下した管理者ID',
    processed_at   DATETIME         NULL                             COMMENT '承認・却下日時',
    rented_at      DATETIME         NULL                             COMMENT '貸出（受け渡し）日時',
    returned_at    DATETIME         NULL                             COMMENT '返却日時（実績）',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP   COMMENT '作成日時（申請日時）',
    updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                         ON UPDATE CURRENT_TIMESTAMP COMMENT '更新日時',
    PRIMARY KEY (id),
    -- 重複チェック用（同一備品・有効状態・期間）
    KEY idx_rental_equipment_period (equipment_id, status, start_date, due_date),
    -- 延滞一覧用（status = 'RENTED' AND due_date < CURDATE()）
    KEY idx_rental_status_due_date (status, due_date),
    -- 自分の貸出状況一覧用
    KEY idx_rental_user_id (user_id, created_at),
    KEY idx_rental_processed_by (processed_by),
    CONSTRAINT fk_rental_equipment
        FOREIGN KEY (equipment_id) REFERENCES equipment (id),
    CONSTRAINT fk_rental_user
        FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_rental_processed_by
        FOREIGN KEY (processed_by) REFERENCES users (id),
    CONSTRAINT chk_rental_period CHECK (start_date <= due_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='貸出';
