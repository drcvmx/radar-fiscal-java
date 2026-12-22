package com.radar.fiscal.efos.infrastructure;

import com.radar.fiscal.efos.domain.EfosImportState;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface EfosImportStateRepository extends JpaRepository<EfosImportState, Short> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<EfosImportState> findWithLockById(Short id);
}
