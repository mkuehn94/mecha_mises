package zone.ancap.mechamises.application.xaccount.service;

import static org.assertj.core.api.Assertions.*;

import java.util.concurrent.*;
import org.junit.jupiter.api.Test;

class AccountSessionTest {
    @Test
    void switchingWaitsForOutstandingWork() throws Exception {
        var started = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<Boolean> switched;
            try (var active = AccountSession.use()) {
                switched = executor.submit(() -> {
                    started.countDown();
                    try (var change = AccountSession.change()) {
                        return true;
                    }
                });
                assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
                assertThatThrownBy(() -> switched.get(50, TimeUnit.MILLISECONDS))
                        .isInstanceOf(TimeoutException.class);
            }
            assertThat(switched.get(5, TimeUnit.SECONDS)).isTrue();
        }
    }
}
