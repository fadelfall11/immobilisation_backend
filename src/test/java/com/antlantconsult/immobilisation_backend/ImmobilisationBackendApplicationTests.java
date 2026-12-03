package com.antlantconsult.immobilisation_backend;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "DB_HOST=${TEST_DB_HOST:localhost}",
        "DB_ENCRYPT=false",
        "DB_TRUST_CERT=true"
})
@ActiveProfiles("dev")
class ImmobilisationBackendApplicationTests {

	@Test
	void contextLoads() {
	}

}
