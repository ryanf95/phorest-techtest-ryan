package com.fruitmachine.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface FruitMachineRepository extends JpaRepository<FruitMachineEntity, String> {

    /**
     * Acquires a row-level pessimistic write lock so concurrent spins or configuration
     * updates on the same machine execute serially without lost float updates.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from FruitMachineEntity m where m.id = :id")
    Optional<FruitMachineEntity> findByIdForUpdate(@Param("id") String id);
}
