CREATE DATABASE IF NOT EXISTS classmate CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE classmate;

CREATE TABLE IF NOT EXISTS accounts (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  tutor_id BIGINT UNSIGNED NULL,
  student_id BIGINT UNSIGNED NULL,
  name VARCHAR(120) NOT NULL,
  phone CHAR(10) NOT NULL,
  role ENUM('tutor','student','parent') NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  otp_hash CHAR(64) NULL,
  otp_expires_at DATETIME NULL,
  otp_sent_at DATETIME NULL,
  otp_attempts TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_accounts_phone_role (phone, role),
  KEY ix_accounts_tutor (tutor_id),
  KEY ix_accounts_student (student_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS classes (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  tutor_id BIGINT UNSIGNED NOT NULL,
  name VARCHAR(140) NOT NULL,
  subjects VARCHAR(500) NOT NULL DEFAULT '',
  schedule_text VARCHAR(255) NOT NULL DEFAULT '',
  monthly_fee DECIMAL(10,2) NOT NULL DEFAULT 0,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY ix_classes_tutor_active (tutor_id, active),
  CONSTRAINT fk_classes_tutor FOREIGN KEY (tutor_id) REFERENCES accounts(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS students (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  tutor_id BIGINT UNSIGNED NOT NULL,
  class_id BIGINT UNSIGNED NULL,
  name VARCHAR(120) NOT NULL,
  guardian_name VARCHAR(120) NULL,
  guardian_phone CHAR(10) NULL,
  monthly_fee DECIMAL(10,2) NOT NULL DEFAULT 0,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY ix_students_tutor_class (tutor_id, class_id, active),
  CONSTRAINT fk_students_tutor FOREIGN KEY (tutor_id) REFERENCES accounts(id),
  CONSTRAINT fk_students_class FOREIGN KEY (class_id) REFERENCES classes(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS attendance (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  tutor_id BIGINT UNSIGNED NOT NULL,
  class_id BIGINT UNSIGNED NOT NULL,
  student_id BIGINT UNSIGNED NOT NULL,
  attendance_date DATE NOT NULL,
  subject VARCHAR(120) NOT NULL DEFAULT 'All subjects',
  present BOOLEAN NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_attendance_session (student_id, attendance_date, subject),
  KEY ix_attendance_tutor_date (tutor_id, attendance_date, class_id),
  CONSTRAINT fk_attendance_tutor FOREIGN KEY (tutor_id) REFERENCES accounts(id),
  CONSTRAINT fk_attendance_class FOREIGN KEY (class_id) REFERENCES classes(id),
  CONSTRAINT fk_attendance_student FOREIGN KEY (student_id) REFERENCES students(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS payments (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  tutor_id BIGINT UNSIGNED NOT NULL,
  student_id BIGINT UNSIGNED NOT NULL,
  period CHAR(7) NOT NULL,
  amount DECIMAL(10,2) NOT NULL,
  method ENUM('cash','upi','bank','other') NOT NULL,
  paid_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY ix_payments_tutor_period (tutor_id, period, paid_at),
  KEY ix_payments_student_period (student_id, period),
  CONSTRAINT fk_payments_tutor FOREIGN KEY (tutor_id) REFERENCES accounts(id),
  CONSTRAINT fk_payments_student FOREIGN KEY (student_id) REFERENCES students(id)
) ENGINE=InnoDB;
