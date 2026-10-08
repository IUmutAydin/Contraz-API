package com.founder.debateservice.repository.debate;

import com.founder.debateservice.entity.debate.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TagRepository extends JpaRepository<Tag, Integer> {
    List<Tag> findByNameIgnoreCaseIn(List<String> names);
    List<Tag> findAllByOrderByNameAsc();
}
