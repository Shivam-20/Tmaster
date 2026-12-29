USE classmate;

-- Fictional local-only records. Never load this file into a shared or production database.
INSERT INTO accounts (id, name, phone, role) VALUES (1, 'Sample Tutor', '9000000000', 'tutor')
  ON DUPLICATE KEY UPDATE name=VALUES(name);
INSERT INTO classes (id, tutor_id, name, subjects, schedule_text, monthly_fee) VALUES
  (1, 1, 'Class 10 · Board prep', 'Mathematics, Science', 'Mon, Wed, Fri · 4:00 PM', 1800),
  (2, 1, 'Class 9 · Foundation', 'Mathematics, English', 'Tue, Thu, Sat · 5:00 PM', 1500)
  ON DUPLICATE KEY UPDATE name=VALUES(name), subjects=VALUES(subjects), schedule_text=VALUES(schedule_text), monthly_fee=VALUES(monthly_fee);
INSERT INTO students (id, tutor_id, class_id, name, guardian_name, guardian_phone, monthly_fee) VALUES
  (1, 1, 1, 'Aarav Sharma', 'Neha Sharma', '9000000001', 1800),
  (2, 1, 2, 'Diya Mehta', 'Rohan Mehta', '9000000002', 1500)
  ON DUPLICATE KEY UPDATE name=VALUES(name), guardian_name=VALUES(guardian_name), guardian_phone=VALUES(guardian_phone);
INSERT INTO accounts (id, tutor_id, student_id, name, phone, role) VALUES
  (2, 1, 1, 'Aarav Sharma', '9000000011', 'student'),
  (3, 1, 1, 'Neha Sharma', '9000000001', 'parent')
  ON DUPLICATE KEY UPDATE name=VALUES(name), student_id=VALUES(student_id), tutor_id=VALUES(tutor_id);
INSERT INTO attendance (tutor_id, class_id, student_id, attendance_date, subject, present) VALUES
  (1, 1, 1, UTC_DATE(), 'All subjects', TRUE),
  (1, 2, 2, UTC_DATE(), 'All subjects', TRUE)
  ON DUPLICATE KEY UPDATE present=VALUES(present);
INSERT INTO payments (tutor_id, student_id, period, amount, method) VALUES
  (1, 1, DATE_FORMAT(UTC_DATE(), '%Y-%m'), 900, 'upi');
