-- =====================================================================
-- 社内備品貸出システム  テスト用サンプルデータ
-- 日付は CURDATE() 基準の相対日付なので、いつ実行しても
-- 「延滞1件」「貸出中1件」などの状態が再現される。
-- パスワードは全員 "password"（BCrypt）
-- =====================================================================

SET NAMES utf8mb4;

-- ユーザー（社員2名・管理者1名）
INSERT INTO users (id, employee_no, password, name, email, department, role) VALUES
 (1, 'A0001', '$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG', '鈴木 一郎', 'suzuki@example.com', '総務部',     'ADMIN'),
 (2, 'E1001', '$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG', '山田 太郎', 'yamada@example.com', '開発部',     'USER'),
 (3, 'E1002', '$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG', '佐藤 花子', 'sato@example.com',   '営業部',     'USER');

-- カテゴリ（3件）
INSERT INTO category (id, name, sort_order) VALUES
 (1, 'ノートPC',   1),
 (2, 'モニター',   2),
 (3, '周辺機器',   3);

-- 備品（8件：うち修理中1件、論理削除済1件）
INSERT INTO equipment (id, category_id, management_no, name, description, status, deleted_at) VALUES
 (1, 1, 'PC-001', 'ノートPC 14インチ（開発用）',  'メモリ32GB / SSD 1TB',       'AVAILABLE',   NULL),
 (2, 1, 'PC-002', 'ノートPC 14インチ（開発用）',  'メモリ32GB / SSD 1TB',       'AVAILABLE',   NULL),
 (3, 1, 'PC-003', 'ノートPC 13インチ（軽量）',    '出張・外出向け',             'MAINTENANCE', NULL),
 (4, 2, 'MN-001', '27インチ 4Kモニター',          'USB-C給電対応',              'AVAILABLE',   NULL),
 (5, 2, 'MN-002', '24インチ フルHDモニター',      NULL,                         'AVAILABLE',   NULL),
 (6, 3, 'PJ-001', 'モバイルプロジェクター',       'HDMIケーブル付属',           'AVAILABLE',   NULL),
 (7, 3, 'CM-001', 'Webカメラ（会議用）',          '広角・マイク内蔵',           'AVAILABLE',   NULL),
 (8, 3, 'KB-001', 'ワイヤレスキーボード',         '旧型のため廃棄',             'AVAILABLE',   DATE_SUB(NOW(), INTERVAL 30 DAY));

-- 貸出（7件：全状態を1件ずつ以上、延滞1件を含む）
INSERT INTO rental (equipment_id, user_id, start_date, due_date, purpose, status,
                    reject_reason, processed_by, processed_at, rented_at, returned_at) VALUES
 -- ① 延滞：返却予定日が3日前なのに RENTED のまま
 (1, 2, DATE_SUB(CURDATE(), INTERVAL 10 DAY), DATE_SUB(CURDATE(), INTERVAL 3 DAY),
  '客先常駐での開発作業のため', 'RENTED',
  NULL, 1, DATE_SUB(NOW(), INTERVAL 11 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY), NULL),
 -- ② 貸出中（期限内）
 (4, 3, DATE_SUB(CURDATE(), INTERVAL 2 DAY), DATE_ADD(CURDATE(), INTERVAL 5 DAY),
  '提案資料作成のため', 'RENTED',
  NULL, 1, DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY), NULL),
 -- ③ 返却済
 (6, 2, DATE_SUB(CURDATE(), INTERVAL 20 DAY), DATE_SUB(CURDATE(), INTERVAL 18 DAY),
  '社内勉強会での発表のため', 'RETURNED',
  NULL, 1, DATE_SUB(NOW(), INTERVAL 21 DAY), DATE_SUB(NOW(), INTERVAL 20 DAY), DATE_SUB(NOW(), INTERVAL 18 DAY)),
 -- ④ 申請中（承認待ち）
 (2, 3, DATE_ADD(CURDATE(), INTERVAL 3 DAY), DATE_ADD(CURDATE(), INTERVAL 7 DAY),
  '展示会でのデモ用', 'REQUESTED',
  NULL, NULL, NULL, NULL, NULL),
 -- ⑤ 承認済（貸出開始日前）
 (7, 2, DATE_ADD(CURDATE(), INTERVAL 1 DAY), DATE_ADD(CURDATE(), INTERVAL 2 DAY),
  'オンライン採用面接のため', 'APPROVED',
  NULL, 1, DATE_SUB(NOW(), INTERVAL 1 DAY), NULL, NULL),
 -- ⑥ 却下
 (5, 2, DATE_ADD(CURDATE(), INTERVAL 5 DAY), DATE_ADD(CURDATE(), INTERVAL 40 DAY),
  '自宅作業用', 'REJECTED',
  '貸出期間が長すぎるため（上限2週間）', 1, DATE_SUB(NOW(), INTERVAL 2 DAY), NULL, NULL),
 -- ⑦ 取消（申請者本人がキャンセル）
 (6, 3, DATE_ADD(CURDATE(), INTERVAL 10 DAY), DATE_ADD(CURDATE(), INTERVAL 10 DAY),
  '部署ミーティング用', 'CANCELED',
  NULL, NULL, NULL, NULL, NULL);
