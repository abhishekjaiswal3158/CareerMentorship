package com.ats.payments;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {
    Optional<PurchaseOrder> findByPublicRef(String publicRef);

    /** Locks the order, so two notifications for it are handled one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PurchaseOrder> findByProviderOrderId(String providerOrderId);

    List<PurchaseOrder> findByUserIdAndStatusOrderByIdDesc(Long userId, PurchaseOrder.Status status);

    @EntityGraph(attributePaths = "user")
    List<PurchaseOrder> findTop200ByOrderByIdDesc();

    boolean existsByProgramId(Long programId);
}
