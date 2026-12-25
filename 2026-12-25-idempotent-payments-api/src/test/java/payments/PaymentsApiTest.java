package payments;

import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class PaymentsApiTest {

    @Value("${local.server.port}")
    int port;

    private RequestSpecification api() {
        return given().port(port).contentType(ContentType.JSON)
                .header("Idempotency-Key", UUID.randomUUID());
    }

    @Test
    void createsAPaymentThatCanBeReadBack() {
        String location = api().body("""
                        {"amount": 25.50, "currency": "EUR"}""")
                .when().post("/payments")
                .then().statusCode(201)
                .body("amount", equalTo(25.5f))
                .body("currency", equalTo("EUR"))
                .body("createdAt", notNullValue())
                .extract().header("Location");

        api().when().get(location)
                .then().statusCode(200)
                .body("id", equalTo(location.substring(location.lastIndexOf('/') + 1)))
                .body("amount", equalTo(25.5f));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"currency\": \"EUR\"}",
            "{\"amount\": 0, \"currency\": \"EUR\"}",
            "{\"amount\": -5, \"currency\": \"EUR\"}",
            "{\"amount\": 1.999, \"currency\": \"EUR\"}",
            "{\"amount\": 10}",
            "{\"amount\": 10, \"currency\": \"euro\"}",
            "{\"amount\": 10, \"currency\": \"eur\"}",
            "{\"amount\": 10, \"currency\": \"ABC\"}",
            "{\"amount\": \"ten\", \"currency\": \"EUR\"}",
            "{\"amount\": 10,",
            ""
    })
    void rejectsAnInvalidPayment(String body) {
        api().body(body)
                .when().post("/payments")
                .then().statusCode(400)
                .contentType("application/problem+json")
                .body("status", equalTo(400));
    }

    @Test
    void saysWhatIsWrongWithEachField() {
        api().body("""
                        {"amount": -5, "currency": "euro"}""")
                .when().post("/payments")
                .then().statusCode(400)
                .body("errors.amount", equalTo("must be greater than 0"))
                .body("errors.currency", equalTo("must be an ISO 4217 currency code, such as EUR"));
    }

    @Test
    void answers404ForAnUnknownPayment() {
        UUID id = UUID.randomUUID();

        api().when().get("/payments/" + id)
                .then().statusCode(404)
                .contentType("application/problem+json")
                .body("detail", endsWith(id.toString()));
    }

    @Test
    void answers400ForAMalformedId() {
        api().when().get("/payments/123")
                .then().statusCode(400)
                .contentType("application/problem+json");
    }
}
