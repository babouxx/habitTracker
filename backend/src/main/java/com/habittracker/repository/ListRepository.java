package com.habittracker.repository;

import com.habittracker.model.ListEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface ListRepository extends JpaRepository<ListEntity, UUID> {
}
