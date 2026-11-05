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
    void createRequest_acceptsThreeHundredCharacterContent() {
        var request = new ArgumentCreateRequest("a".repeat(300), null);

        var violations = validator.validate(request);

        assertThat(violations).isEmpty();
    }

    @Test
    void createRequest_rejectsContentOverThreeHundredCharacters() {
        var request = new ArgumentCreateRequest("a".repeat(301), null);

        var violations = validator.validate(request);

        assertThat(violations).hasSize(1);
        assertThat(violations).extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("content");
    }

    @Test
    void updateRequest_acceptsThreeHundredCharacterContent() {
        var request = new ArgumentUpdateRequest("a".repeat(300));

        var violations = validator.validate(request);

        assertThat(violations).isEmpty();
    }

    @Test
    void updateRequest_rejectsContentOverThreeHundredCharacters() {
        var request = new ArgumentUpdateRequest("a".repeat(301));

        var violations = validator.validate(request);

        assertThat(violations).hasSize(1);
        assertThat(violations).extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("content");
    }
}
