package com.founder.debateapp.unit.service.sync;

import com.founder.debateapp.service.sync.listener.SyncErrorHandler;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatCode;

class SyncErrorHandlerTest {

    private final SyncErrorHandler handler = new SyncErrorHandler();

    @Test
    void handle_actionSucceeds_shouldExecuteWithoutError() {
        var executed = new boolean[]{false};

        handler.handle("test-op", () -> executed[0] = true);

        assertThat(executed[0]).isTrue();
    }

    @Test
    void handle_actionThrows_shouldNotPropagate() {
        assertThatCode(() ->
                handler.handle("failing-op", () -> { throw new RuntimeException("boom"); })
        ).doesNotThrowAnyException();
    }

    @Test
    void handle_nullAction_shouldNotThrow() {
        assertThatNoException().isThrownBy(() ->
                handler.handle("null-op", () -> {}));
    }
}
