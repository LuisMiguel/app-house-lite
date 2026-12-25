INSERT INTO user_module_role (user_id, module_id, role)
SELECT u.id, m.id, 'ADMIN'
FROM app_user u
JOIN user_module_role admin_users
  ON admin_users.user_id = u.id AND admin_users.role = 'ADMIN'
JOIN app_module users_module
  ON users_module.id = admin_users.module_id AND users_module.code = 'users'
CROSS JOIN app_module m
WHERE u.status = 'APPROVED'
  AND m.code IN ('mailbox', 'mail-filters')
ON CONFLICT (user_id, module_id) DO NOTHING;
