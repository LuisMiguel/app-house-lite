package com.apphouse.mailbox.api.validation;

import com.apphouse.mailbox.domain.model.MailAccount;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Validador de {@link ValidEmail}. Delega en el dominio para aceptar exactamente el mismo formato.
 */
public class ValidEmailValidator implements ConstraintValidator<ValidEmail, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return value == null || value.isBlank() || MailAccount.isValidEmail(value);
    }
}
