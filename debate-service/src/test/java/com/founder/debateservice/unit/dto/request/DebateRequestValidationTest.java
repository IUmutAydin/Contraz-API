package com.founder.debateservice.unit.dto.request;

import com.founder.debateservice.dto.request.debate.DebateCreateRequest;
import com.founder.debateservice.dto.request.debate.DebatePatchRequest;
import com.founder.debateservice.dto.request.debate.DebateUpdateRequest;
import com.founder.debateservice.entity.debate.DebateFormat;
import com.founder.debateservice.entity.debate.DebateVisibility;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class DebateRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void allRequests_acceptDescriptionAtMaxLength() {
        var description = "a".repeat(400);

        assertThat(validator.validate(create(description, List.of("education"), 60))).isEmpty();
        assertThat(validator.validate(update(description, List.of("education"), 60))).isEmpty();
        assertThat(validator.validate(patch(description, List.of("education"), 60))).isEmpty();
    }

    @Test
    void allRequests_rejectDescriptionOverMaxLength() {
        var description = "a".repeat(401);

        assertSingleViolation(create(description, List.of("education"), 60), "settings.description");
        assertSingleViolation(update(description, List.of("education"), 60), "settings.description");
        assertSingleViolation(patch(description, List.of("education"), 60), "settings.description");
    }

    @Test
    void allRequests_acceptTagAtMaxLength() {
        var tags = List.of("a".repeat(30));

        assertThat(validator.validate(create(null, tags, 60))).isEmpty();
        assertThat(validator.validate(update(null, tags, 60))).isEmpty();
        assertThat(validator.validate(patch(null, tags, 60))).isEmpty();
    }

    @Test
    void allRequests_rejectTagOverMaxLength() {
        var tags = List.of("a".repeat(31));

        assertViolation(create(null, tags, 60), "tags");
        assertViolation(update(null, tags, 60), "tags");
        assertViolation(patch(null, tags, 60), "tags");
    }

    @Test
    void allRequests_rejectMoreThanTenTags() {
        var tags = IntStream.rangeClosed(1, 11).mapToObj(i -> "tag-%02d".formatted(i)).toList();

        assertViolation(create(null, tags, 60), "tags");
        assertViolation(update(null, tags, 60), "tags");
        assertViolation(patch(null, tags, 60), "tags");
    }

    @Test
    void allRequests_acceptDurationAtUpperBound() {
        assertThat(validator.validate(create(null, List.of("education"), 480))).isEmpty();
        assertThat(validator.validate(update(null, List.of("education"), 480))).isEmpty();
        assertThat(validator.validate(patch(null, List.of("education"), 480))).isEmpty();
    }

    @Test
    void allRequests_rejectDurationOverUpperBound() {
        assertViolation(create(null, List.of("education"), 481), "durationMinutes");
        assertViolation(update(null, List.of("education"), 481), "durationMinutes");
        assertViolation(patch(null, List.of("education"), 481), "durationMinutes");
    }

    @Test
    void allRequests_rejectNonPositiveDuration() {
        assertViolation(create(null, List.of("education"), 0), "durationMinutes");
        assertViolation(update(null, List.of("education"), 0), "durationMinutes");
        assertViolation(patch(null, List.of("education"), 0), "durationMinutes");
    }

    private void assertSingleViolation(Object request, String propertyPath) {
        var violations = validator.validate(request);

        assertThat(violations).hasSize(1);
        assertThat(violations).extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly(propertyPath);
    }

    private void assertViolation(Object request, String pathFragment) {
        var violations = validator.validate(request);

        assertThat(violations).isNotEmpty();
        assertThat(violations).extracting(violation -> violation.getPropertyPath().toString())
                .anyMatch(path -> path.contains(pathFragment));
    }

    private DebateCreateRequest create(String description, List<String> tags, Integer durationMinutes) {
        return new DebateCreateRequest(new DebateCreateRequest.Settings(
                "Valid title", description, DebateFormat.ONE_VS_ONE, DebateVisibility.PUBLIC,
                "en", 10, null, durationMinutes, "Valid rules", tags));
    }

    private DebateUpdateRequest update(String description, List<String> tags, Integer durationMinutes) {
        return new DebateUpdateRequest(new DebateUpdateRequest.Settings(
                "Valid title", description, DebateFormat.ONE_VS_ONE, DebateVisibility.PUBLIC,
                "en", null, durationMinutes, "Valid rules", tags, null));
    }

    private DebatePatchRequest patch(String description, List<String> tags, Integer durationMinutes) {
        return new DebatePatchRequest(new DebatePatchRequest.Settings(
                "Valid title", description, DebateFormat.ONE_VS_ONE, DebateVisibility.PUBLIC,
                "en", null, durationMinutes, "Valid rules", tags, null));
    }
}
