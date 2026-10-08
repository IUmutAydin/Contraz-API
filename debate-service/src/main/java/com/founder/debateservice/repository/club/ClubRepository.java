package com.founder.debateservice.repository.club;

import com.founder.debateservice.entity.club.Club;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ClubRepository extends JpaRepository<Club, Integer> {

    Optional<Club> findByIdAndDeletedFalse(Integer id);
}
