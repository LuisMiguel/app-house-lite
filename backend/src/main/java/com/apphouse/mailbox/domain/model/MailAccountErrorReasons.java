package com.apphouse.mailbox.domain.model;

/**
 * Códigos estables de motivo del último error de una cuenta de correo, almacenados en
 * {@code mail_account.last_error_message} y expuestos por la API en {@code lastErrorMessage}.
 */
public interface MailAccountErrorReasons {

    String MAIL_ACCOUNT_EMAIL_DUPLICATED = "MAIL_ACCOUNT_EMAIL_DUPLICATED";
    String MAIL_ACCOUNT_EMAIL_MISMATCH = "MAIL_ACCOUNT_EMAIL_MISMATCH";
    String MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED = "MAIL_ACCOUNT_GOOGLE_AUTH_REJECTED";
    String MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR = "MAIL_ACCOUNT_GOOGLE_OAUTH_ERROR";
    String USER_DENIED = "USER_DENIED";
}
