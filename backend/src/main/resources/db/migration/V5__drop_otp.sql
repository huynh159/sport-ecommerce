-- Bo dang ky bang OTP qua email. is_verified gio nghia la Google da xac nhan chu email.
ALTER TABLE users DROP COLUMN otp_code, DROP COLUMN otp_expiry, DROP COLUMN otp_attempts, DROP COLUMN otp_sent_at;
