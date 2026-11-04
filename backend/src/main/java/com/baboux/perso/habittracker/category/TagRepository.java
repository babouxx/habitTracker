package com.baboux.perso.habittracker.category;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface TagRepository extends JpaRepository<Tag, Long> {

    List<Tag> findByUserIdOrderByName(Long userId);

    List<Tag> findByUserIdAndIdIn(Long userId, Collection<Long> ids);
}
