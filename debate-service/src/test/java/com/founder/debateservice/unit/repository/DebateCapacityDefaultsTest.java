package com.founder.debateservice.unit.repository;

import com.founder.debateservice.entity.debate.Debate;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.founder.debateservice.repository.debate.DebateParticipantRepository;
import com.founder.debateservice.repository.debate.DebateRepository;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import static org.assertj.core.api.Assertions.assertThat;

class DebateCapacityDefaultsTest {

    @Test
    void debateEntity_defaultCapacityLimits_shouldBeRoom200AndDebaters20() {
        var debate = Debate.builder().build();

        assertThat(debate.getMaxParticipants()).isEqualTo(200);
        assertThat(debate.getMaxDebaters()).isEqualTo(20);
    }

    @Test
    void countByDebateIdAndStatus_shouldCountParticipantRowsByStatusParameter() {
        var query = repositoryQuery("countByDebateIdAndStatus", Integer.class, ParticipantStatus.class);

        assertThat(query).contains("COUNT(p)");
        assertThat(query).contains("p.debate.id = :debateId");
        assertThat(query).contains("p.status = :status");
    }

    @Test
    void findByIdAndDeletedFalseForUpdate_shouldLockDebateRowForWrite() throws Exception {
        var method = DebateRepository.class.getMethod("findByIdAndDeletedFalseForUpdate", Integer.class);

        assertThat(method.getAnnotation(Lock.class).value()).isEqualTo(LockModeType.PESSIMISTIC_WRITE);
    }

    @Test
    void capacityMigration_shouldBackfillDebatersAndBumpRoomDefault() throws Exception {
        var migration = migrationFile();

        assertThat(migration).contains("ADD COLUMN max_debaters INTEGER NOT NULL DEFAULT 20");
        assertThat(migration).contains("LEAST(max_participants, 20)");
        assertThat(migration).contains("UPDATE debates SET max_participants = 200");
        assertThat(migration).contains("ALTER COLUMN max_participants SET DEFAULT 200");
    }

    private String repositoryQuery(String methodName, Class<?>... parameterTypes) {
        for (var method : DebateParticipantRepository.class.getDeclaredMethods()) {
            if (!method.getName().equals(methodName) || method.getParameterCount() != parameterTypes.length) {
                continue;
            }
            var parameterMatch = true;
            for (int i = 0; i < parameterTypes.length; i++) {
                if (method.getParameterTypes()[i] != parameterTypes[i]) {
                    parameterMatch = false;
                }
            }
            if (parameterMatch) {
                return method.getAnnotation(Query.class).value();
            }
        }
        throw new AssertionError("Repository method not found: " + methodName);
    }

    private String migrationFile() throws Exception {
        try (var stream = DebateCapacityDefaultsTest.class.getResourceAsStream("/db/migration/V6__capacity_limits.sql")) {
            assertThat(stream).isNotNull();
            return new String(stream.readAllBytes());
        }
    }
}
