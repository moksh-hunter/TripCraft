package com.tripcraft;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TripCraftApplicationTests {

    @Autowired ApplicationContext context;

    @Test
    void contextStartsWithEmbeddedServer() {
        assertThat(context.getBeansOfType(DataSource.class)).isEmpty();
    }
}
