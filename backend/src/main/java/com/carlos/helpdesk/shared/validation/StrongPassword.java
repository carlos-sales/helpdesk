package com.carlos.helpdesk.shared.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// Política de senha do sistema: de 10 a 128 caracteres, com pelo menos uma letra e um número.
@Documented
@Constraint(validatedBy = {})
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
@NotBlank
@Size(min = 10, max = 128)
@Pattern(regexp = "^(?=.*\\p{L})(?=.*\\d).*$")
@ReportAsSingleViolation
public @interface StrongPassword {

    String message() default "A senha deve ter de 10 a 128 caracteres, com letras e números.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
