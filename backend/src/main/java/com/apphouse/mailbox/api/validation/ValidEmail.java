package com.apphouse.mailbox.api.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Valida el formato de un email usando la misma regla lineal que el dominio
 * {@code MailAccount#isValidEmail(String)}, sin expresiones regulares.
 */
@Documented
@Constraint(validatedBy = ValidEmailValidator.class)
@Target({
        ElementType.FIELD,
        ElementType.METHOD,
        ElementType.PARAMETER,
        ElementType.CONSTRUCTOR,
        ElementType.ANNOTATION_TYPE,
        ElementType.TYPE_USE,
        ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidEmail {

    String message() default "Formato de correo electrónico inválido";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
