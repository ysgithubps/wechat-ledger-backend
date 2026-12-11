USE ledger;

-- 旧版房源 code 是全局唯一。切到微信 openid 后，不同用户允许相同房源ID。
-- 执行后若提示 uk_house_user_code 已存在，忽略第二条即可。
ALTER TABLE house DROP INDEX uk_house_code;
ALTER TABLE house ADD UNIQUE KEY uk_house_user_code (user_id, code);
