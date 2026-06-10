package com.founder.debateapp.repository.debate;

import com.founder.debateapp.entity.debate.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TagRepository extends JpaRepository<Tag, Integer> {
    Optional<Tag> findByNameIgnoreCase(String name);
    List<Tag> findByNameIgnoreCaseIn(List<String> names);
    List<Tag> findAllByOrderByNameAsc();
}
