-- Reference schema (MySQL 8). You do NOT need to run this:
-- Hibernate creates / updates these tables automatically when the backend starts (ddl-auto=update).
-- It is included for your project report and for manual setup.

CREATE DATABASE IF NOT EXISTS intelliflow CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE intelliflow;

CREATE TABLE IF NOT EXISTS users (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    email       VARCHAR(150) NOT NULL UNIQUE,
    password    VARCHAR(255) NOT NULL,            -- BCrypt hash, never the real password
    created_at  DATETIME(6)  NOT NULL
);

CREATE TABLE IF NOT EXISTS code_reviews (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id            BIGINT       NOT NULL,
    language           VARCHAR(10)  NOT NULL,     -- JAVA / PYTHON / CPP
    problem_title      VARCHAR(150),
    code               LONGTEXT     NOT NULL,
    feedback           VARCHAR(2000),             -- summary text
    complexity         VARCHAR(100),              -- time complexity, e.g. O(n)
    space_complexity   VARCHAR(100),
    score              INT          NOT NULL,
    detected_patterns  VARCHAR(500),              -- comma separated
    result_json        LONGTEXT,                  -- complete review, so history can reopen it exactly
    created_at         DATETIME(6)  NOT NULL,
    INDEX idx_review_user (user_id)
);

CREATE TABLE IF NOT EXISTS achievements (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT      NOT NULL,
    badge      VARCHAR(60) NOT NULL,
    earned_at  DATETIME(6) NOT NULL,
    UNIQUE KEY uk_user_badge (user_id, badge)
);
