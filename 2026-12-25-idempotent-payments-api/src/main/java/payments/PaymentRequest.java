package payments;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

@AmountFitsCurrency
public record PaymentRequest(
        @NotNull @Positive @DecimalMax("9999999999") BigDecimal amount,
        @NotNull @CurrencyCode String currency) {

    /** Compares amounts by value, so 25.5 and 25.50 are the same payment. */
    boolean isSameAs(PaymentRequest other) {
        return amount.compareTo(other.amount) == 0 && currency.equals(other.currency);
    }
}
