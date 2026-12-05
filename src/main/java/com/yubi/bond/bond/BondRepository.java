package com.yubi.bond.bond;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BondRepository extends JpaRepository<BondEntity, UUID> {

    List<BondEntity> findAllByOrderByCreatedAtDesc();
}
