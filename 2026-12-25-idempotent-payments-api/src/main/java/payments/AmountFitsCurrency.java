package payments;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Currency;

/** The amount can't have more decimals than its currency: none in JPY, two in EUR, three in KWD. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = AmountFitsCurrency.Validator.class)
public @interface AmountFitsCurrency {

    String message() default "has too many decimals for its currency";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<AmountFitsCurrency, PaymentRequest> {

        private final CurrencyCode.Validator currencyCode = new CurrencyCode.Validator();

        @Override
        public boolean isValid(PaymentRequest request, ConstraintValidatorContext context) {
            // Missing amounts and unknown currencies are reported by the constraints on the fields
            if (request.amount() == null || request.currency() == null
                    || !currencyCode.isValid(request.currency(), context)) {
                return true;
            }
            // Special codes such as XAU (gold) have no decimals defined and report -1
            int allowed = Math.max(0, Currency.getInstance(request.currency()).getDefaultFractionDigits());
            if (request.amount().stripTrailingZeros().scale() <= allowed) {
                return true;
            }
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(
                            "must have at most %d decimals in %s".formatted(allowed, request.currency()))
                    .addPropertyNode("amount")
                    .addConstraintViolation();
            return false;
        }
    }
}
