-- =====================================================================
-- 主要クエリ（設計確認用。JPA の @Query にそのまま流用可能）
-- =====================================================================

-- ① 延滞一覧（管理者ダッシュボード）
SELECT r.id, e.management_no, e.name AS equipment_name, u.name AS user_name,
       r.due_date, DATEDIFF(CURDATE(), r.due_date) AS overdue_days
FROM rental r
JOIN equipment e ON e.id = r.equipment_id
JOIN users     u ON u.id = r.user_id
WHERE r.status = 'RENTED'
  AND r.due_date < CURDATE()
ORDER BY r.due_date;

-- ② 重複チェック（新規申請 :equipmentId, :startDate, :dueDate が貸出可能か）
--    期間が重なる条件： 既存.start_date <= 新.due_date AND 既存.due_date >= 新.start_date
--    延滞中（RENTED かつ返却予定日超過）の備品は、日付に関係なく貸出不可とする
SELECT COUNT(*) AS conflict_count
FROM rental r
WHERE r.equipment_id = 1                      -- :equipmentId
  AND (
        ( r.status IN ('REQUESTED', 'APPROVED', 'RENTED')
          AND r.start_date <= DATE_ADD(CURDATE(), INTERVAL 7 DAY)   -- :dueDate
          AND r.due_date   >= DATE_ADD(CURDATE(), INTERVAL 1 DAY) ) -- :startDate
     OR ( r.status = 'RENTED' AND r.due_date < CURDATE() )
      );

-- ③ 備品一覧（今日の貸出可否つき、カテゴリ絞り込み）
SELECT e.id, e.management_no, e.name, c.name AS category_name, e.status,
       CASE
         WHEN e.status <> 'AVAILABLE' THEN '利用不可'
         WHEN EXISTS (SELECT 1 FROM rental r
                      WHERE r.equipment_id = e.id
                        AND r.status IN ('APPROVED', 'RENTED')
                        AND r.start_date <= CURDATE()
                        AND (r.due_date >= CURDATE() OR r.status = 'RENTED'))
           THEN '貸出中'
         ELSE '貸出可'
       END AS availability
FROM equipment e
JOIN category c ON c.id = e.category_id
WHERE e.deleted_at IS NULL
  -- AND e.category_id = :categoryId
ORDER BY c.sort_order, e.management_no;

-- ④ 自分の貸出状況
SELECT r.id, e.management_no, e.name, r.start_date, r.due_date, r.status, r.reject_reason
FROM rental r
JOIN equipment e ON e.id = r.equipment_id
WHERE r.user_id = 2                           -- :loginUserId
ORDER BY r.created_at DESC;
