package io.github.saniya513.fraudalert.domain;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AlertRepository extends JpaRepository<Alert, Long> {

    Optional<Alert> findByCheck(FraudCheck check);

    /** Alerts with one status, riskiest first, then oldest first. */
    @EntityGraph(attributePaths = "check")
    @Query(value = """
            select a from Alert a join a.check c
            where a.status = :status
            order by c.riskScore desc, a.openedAt asc
            """,
            countQuery = "select count(a) from Alert a where a.status = :status")
    Page<Alert> findByStatusRiskiestFirst(@Param("status") AlertStatus status, Pageable pageable);
}
