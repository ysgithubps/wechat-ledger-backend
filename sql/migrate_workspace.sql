USE ledger;

-- 已有库升级到工作空间模型。可重复执行安全段；ALTER 若列已存在会报错，可忽略该条。

ALTER TABLE app_user ADD COLUMN active_workspace_id BIGINT NULL;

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

ALTER TABLE house ADD COLUMN workspace_id BIGINT NULL;
ALTER TABLE income_record ADD COLUMN workspace_id BIGINT NULL;
ALTER TABLE expense_record ADD COLUMN workspace_id BIGINT NULL;

INSERT INTO workspace (name, owner_user_id, created_at)
SELECT CONCAT(IFNULL(NULLIF(TRIM(nickname), ''), '用户'), '的台账'), id, NOW()
FROM app_user au
WHERE NOT EXISTS (SELECT 1 FROM workspace w WHERE w.owner_user_id = au.id);

INSERT INTO workspace_member (workspace_id, user_id, role, joined_at)
SELECT w.id, w.owner_user_id, 'OWNER', NOW()
FROM workspace w
WHERE NOT EXISTS (
  SELECT 1 FROM workspace_member m WHERE m.workspace_id = w.id AND m.user_id = w.owner_user_id
);

UPDATE app_user au
INNER JOIN workspace w ON w.owner_user_id = au.id
SET au.active_workspace_id = w.id
WHERE au.active_workspace_id IS NULL;

UPDATE house h
INNER JOIN workspace w ON w.owner_user_id = h.user_id
SET h.workspace_id = w.id
WHERE h.workspace_id IS NULL;

UPDATE income_record r
INNER JOIN workspace w ON w.owner_user_id = r.user_id
SET r.workspace_id = w.id
WHERE r.workspace_id IS NULL;

UPDATE expense_record r
INNER JOIN workspace w ON w.owner_user_id = r.user_id
SET r.workspace_id = w.id
WHERE r.workspace_id IS NULL;

ALTER TABLE house MODIFY workspace_id BIGINT NOT NULL;
ALTER TABLE income_record MODIFY workspace_id BIGINT NOT NULL;
ALTER TABLE expense_record MODIFY workspace_id BIGINT NOT NULL;

ALTER TABLE house DROP INDEX uk_house_user_code;
ALTER TABLE house DROP INDEX uk_house_code;

ALTER TABLE house ADD UNIQUE KEY uk_house_workspace_code (workspace_id, code);
