-- Default admin user (password: admin123)
INSERT INTO users (username, email, password, role, created_at, updated_at) 
VALUES ('admin', 'admin@wiremit.com', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2uheWG/igi.', 'ADMIN', NOW(), NOW());