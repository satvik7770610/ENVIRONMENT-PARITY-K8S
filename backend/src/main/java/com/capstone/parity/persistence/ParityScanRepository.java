package com.capstone.parity.persistence;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface ParityScanRepository extends JpaRepository<ParityScanEntity, Long> {
    List<ParityScanEntity> findAllByUser_IdOrderByCreatedAtDesc(Long userId);
    Optional<ParityScanEntity> findByIdAndUser_Id(Long id, Long userId);
}
