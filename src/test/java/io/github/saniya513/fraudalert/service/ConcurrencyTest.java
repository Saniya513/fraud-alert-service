package io.github.saniya513.fraudalert.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import io.github.saniya513.fraudalert.IntegrationTest;

class ConcurrencyTest extends IntegrationTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void same_transfer_sent_ten_times_at_once_is_saved_exactly_once() throws Exception {
        var body = transfer(newAccount(), newAccount(), "15000.00", Instant.parse("2027-05-05T15:00:00Z"));
        UUID transferId = UUID.fromString((String) body.get("transferId"));
        var start = new CountDownLatch(1);

        List<Future<String>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(10)) {
            for (int i = 0; i < 10; i++) {
                Callable<String> call = () -> {
                    start.await();
                    return check(body).get("decision").asString();
                };
                results.add(pool.submit(call));
            }
            start.countDown();
            for (Future<String> r : results) {
                assertThat(r.get()).isEqualTo("Hold");
            }
        }

        Integer rows = jdbc.queryForObject("select count(*) from fraud_checks where transfer_id = ?", Integer.class, transferId);
        Integer alertRows = jdbc.queryForObject(
                "select count(*) from alerts a join fraud_checks c on c.id = a.check_id where c.transfer_id = ?",
                Integer.class, transferId);
        assertThat(rows).isEqualTo(1);
        assertThat(alertRows).isEqualTo(1);
    }

    @Test
    void a_check_answers_well_inside_the_two_second_limit() throws Exception {
        String from = newAccount();
        Instant at = Instant.parse("2027-05-06T15:00:00Z");
        for (int i = 0; i < 10; i++) { // warm up
            check(transfer(newAccount(), newAccount(), "10.00", at));
        }
        int runs = 30;
        long started = System.nanoTime();
        for (int i = 0; i < runs; i++) {
            check(transfer(from, newAccount(), "10.00", at.plusSeconds(i * 120L)));
        }
        double averageMs = (System.nanoTime() - started) / 1_000_000.0 / runs;
        assertThat(averageMs).as("average ms per check").isLessThan(100);
    }
}
