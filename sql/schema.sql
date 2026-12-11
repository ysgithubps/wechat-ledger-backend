CREATE DATABASE IF NOT EXISTS ledger DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE ledger;

CREATE TABLE IF NOT EXISTS app_user (
  id BIGINT NOT NULL AUTO_INCREMENT,
  openid VARCHAR(128) NOT NULL,
  nickname VARCHAR(128),
  created_at DATETIME NOT NULL,
  active_workspace_id BIGINT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_openid (openid)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS user_token (
  id BIGINT NOT NULL AUTO_INCREMENT,
  token VARCHAR(64) NOT NULL,
  user_id BIGINT NOT NULL,
  created_at DATETIME NOT NULL,
  expires_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_token_value (token),
  KEY idx_token_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS workspace (
  id BIGINT NOT NULL AUTO_INCREMENT,
  name VARCHAR(128) NOT NULL,
  owner_user_id BIGINT NOT NULL,
  created_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  KEY idx_workspace_owner (owner_user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS workspace_member (
  id BIGINT NOT NULL AUTO_INCREMENT,
  workspace_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  role VARCHAR(16) NOT NULL,
  joined_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_workspace_user (workspace_id, user_id),
  KEY idx_member_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS workspace_invite (
  id BIGINT NOT NULL AUTO_INCREMENT,
  token VARCHAR(64) NOT NULL,
  workspace_id BIGINT NOT NULL,
  created_by BIGINT NOT NULL,
  expires_at DATETIME NOT NULL,
  created_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_invite_token (token),
  KEY idx_invite_workspace (workspace_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS house (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  workspace_id BIGINT NOT NULL,
  code VARCHAR(64) NOT NULL,
  name VARCHAR(128) NOT NULL,
  address VARCHAR(255),
  area DECIMAL(10, 2),
  layout VARCHAR(64),
  start_date DATE,
  investment DECIMAL(14, 2) NOT NULL DEFAULT 0,
  status VARCHAR(16),
  notes VARCHAR(500),
  PRIMARY KEY (id),
  UNIQUE KEY uk_house_workspace_code (workspace_id, code),
  KEY idx_house_user (user_id),
  KEY idx_house_workspace (workspace_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS income_record (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  workspace_id BIGINT NOT NULL,
  month CHAR(7) NOT NULL,
  house_code VARCHAR(64) NOT NULL,
  rent DECIMAL(14, 2) NOT NULL DEFAULT 0,
  other_income DECIMAL(14, 2) NOT NULL DEFAULT 0,
  notes VARCHAR(500),
  PRIMARY KEY (id),
  KEY idx_income_month_house (month, house_code),
  KEY idx_income_user (user_id),
  KEY idx_income_workspace (workspace_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS expense_record (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  workspace_id BIGINT NOT NULL,
  month CHAR(7) NOT NULL,
  house_code VARCHAR(64) NOT NULL,
  category VARCHAR(64) NOT NULL,
  amount DECIMAL(14, 2) NOT NULL DEFAULT 0,
  notes VARCHAR(500),
  PRIMARY KEY (id),
  KEY idx_expense_month_house (month, house_code),
  KEY idx_expense_user (user_id),
  KEY idx_expense_workspace (workspace_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
