package com.founder.userservice.repository.club;

import com.founder.userservice.entity.club.Club;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ClubRepository extends JpaRepository<Club, Integer> {

    Optional<Club> findByIdAndDeletedFalse(Integer id);

    Page<Club> findAllByDeletedFalse(Pageable pageable);
}
