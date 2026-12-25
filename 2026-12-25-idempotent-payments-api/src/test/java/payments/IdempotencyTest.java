package payments;

import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class IdempotencyTest {

    private static final String PAYMENT = """
            {"amount": 25.50, "currency": "EUR"}""";

    @Value("${local.server.port}")
    int port;

    private final String key = UUID.randomUUID().toString();

    private ValidatableResponse pay(String key, String body) {
        return given().port(port).contentType(ContentType.JSON).header("Idempotency-Key", key).body(body)
                .when().post("/payments")
                .then();
    }

    @Test
    void repeatingARequestReturnsTheFirstPayment() {
        var first = pay(key, PAYMENT).statusCode(201).header("Idempotency-Replayed", nullValue()).extract();

        pay(key, PAYMENT)
                .statusCode(201)
                .header("Idempotency-Replayed", "true")
                .header("Location", first.header("Location"))
                .body(equalTo(first.asString()));
    }

    @Test
    void differentKeysCreateDifferentPayments() {
        String first = pay(key, PAYMENT).statusCode(201).extract().path("id");

        pay(UUID.randomUUID().toString(), PAYMENT).statusCode(201).body("id", not(equalTo(first)));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"amount\": 99, \"currency\": \"EUR\"}",
            "{\"amount\": 25.50, \"currency\": \"USD\"}"
    })
    void rejectsAKeyThatWasUsedForAnotherPayment(String otherPayment) {
        pay(key, PAYMENT).statusCode(201);

        pay(key, otherPayment)
                .statusCode(422)
                .contentType("application/problem+json")
                .body("detail", containsString("already used"));
    }

    @Test
    void treatsTheSameAmountWrittenDifferentlyAsARepeat() {
        String first = pay(key, PAYMENT).statusCode(201).extract().path("id");

        pay(key, """
                {"currency": "EUR", "amount": 25.5}""")
                .statusCode(201)
                .body("id", equalTo(first));
    }

    @Test
    void aRejectedPaymentDoesNotUseUpTheKey() {
        pay(key, """
                {"amount": -1, "currency": "EUR"}""").statusCode(400);

        pay(key, PAYMENT).statusCode(201).header("Idempotency-Replayed", nullValue());
    }

    @Test
    void requiresAKey() {
        given().port(port).contentType(ContentType.JSON).body(PAYMENT)
                .when().post("/payments")
                .then().statusCode(400)
                .contentType("application/problem+json")
                .body("detail", containsString("Idempotency-Key"));
    }

    @Test
    void rejectsAnEmptyKey() {
        pay("", PAYMENT).statusCode(400).body("detail", containsString("Idempotency-Key"));
    }

    @Test
    void rejectsAKeyThatIsTooLong() {
        pay("k".repeat(256), PAYMENT).statusCode(400).body("detail", containsString("255"));
    }
}
