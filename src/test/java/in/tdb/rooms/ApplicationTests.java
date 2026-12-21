package in.tdb.rooms;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApplicationTests {

    @Autowired
    private TestRestTemplate http;

    @Test
    void openApiDocumentAndSwaggerUiAreServed() {
        ResponseEntity<String> apiDocs = http.getForEntity("/v3/api-docs", String.class);
        ResponseEntity<String> swaggerUi = http.getForEntity("/swagger-ui/index.html", String.class);

        assertThat(apiDocs.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(apiDocs.getBody()).contains("\"openapi\"");
        assertThat(swaggerUi.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
