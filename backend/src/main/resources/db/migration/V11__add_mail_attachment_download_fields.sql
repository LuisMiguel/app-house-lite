ALTER TABLE mail_attachment
    ADD COLUMN error_reason VARCHAR(500);

CREATE INDEX ix_mail_attachment_status_downloaded_at
    ON mail_attachment (status, downloaded_at);
