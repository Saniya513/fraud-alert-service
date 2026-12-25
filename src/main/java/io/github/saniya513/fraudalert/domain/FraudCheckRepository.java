package io.github.saniya513.fraudalert.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.saniya513.fraudalert.rules.PastTransfer;

public interface FraudCheckRepository extends JpaRepository<FraudCheck, Long> {

    @EntityGraph(attributePaths = "reasons")
    Optional<FraudCheck> findByTransferId(UUID transferId);

    /** One query for everything the history rules need about the sending account. */
    @Query("""
            select new io.github.saniya513.fraudalert.rules.PastTransfer(
                c.toAccountId, c.amount, c.requestedAt,
                case when c.decision = io.github.saniya513.fraudalert.rules.Decision.REJECT
                       or c.outcome = io.github.saniya513.fraudalert.domain.Outcome.REVERSED
                     then false else true end)
            from FraudCheck c
            where c.fromAccountId = :account and c.requestedAt >= :from and c.requestedAt <= :to
            order by c.requestedAt
            """)
    List<PastTransfer> history(@Param("account") String fromAccountId,
                               @Param("from") Instant from,
                               @Param("to") Instant to);

    /** Has this account ever really paid this receiver before (not rejected, not reversed)? */
    @Query("""
            select count(c) > 0 from FraudCheck c
            where c.fromAccountId = :from and c.toAccountId = :to and c.requestedAt <= :before
              and c.decision <> io.github.saniya513.fraudalert.rules.Decision.REJECT
              and (c.outcome is null or c.outcome <> io.github.saniya513.fraudalert.domain.Outcome.REVERSED)
            """)
    boolean hasPaidBefore(@Param("from") String fromAccountId,
                          @Param("to") String toAccountId,
                          @Param("before") Instant before);
}
