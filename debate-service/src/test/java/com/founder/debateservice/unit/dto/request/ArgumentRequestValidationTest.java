package com.founder.debateservice.unit.dto.request;

import com.founder.debateservice.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateservice.dto.request.debate.ArgumentUpdateRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ArgumentRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void createRequest_acceptsFiveHundredCharacterContent() {
        var request = new ArgumentCreateRequest("a".repeat(500), null);

        var violations = validator.validate(request);

        assertThat(violations).isEmpty();
    }

    @Test
    void createRequest_rejectsContentOverFiveHundredCharacters() {
        var request = new ArgumentCreateRequest("a".repeat(501), null);

        var violations = validator.validate(request);

        assertThat(violations).hasSize(1);
        assertThat(violations).extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("content");
    }

    @Test
    void updateRequest_acceptsFiveHundredCharacterContent() {
        var request = new ArgumentUpdateRequest("a".repeat(500));

        var violations = validator.validate(request);

        assertThat(violations).isEmpty();
    }

    @Test
    void updateRequest_rejectsContentOverFiveHundredCharacters() {
        var request = new ArgumentUpdateRequest("a".repeat(501));

        var violations = validator.validate(request);

        assertThat(violations).hasSize(1);
        assertThat(violations).extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("content");
    }
}
