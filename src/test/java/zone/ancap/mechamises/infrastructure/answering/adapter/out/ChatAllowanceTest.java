package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.audit.port.out.Expenses;
import zone.ancap.mechamises.domain.answering.AuthorId;
import zone.ancap.mechamises.domain.audit.Provider;
import zone.ancap.mechamises.domain.policy.Usd;

class ChatAllowanceTest {
    private final Expenses expenses = mock(Expenses.class);
    private final ChatAllowance allowance = new ChatAllowance(expenses, Usd.of("1"));

    @Test
    void stopsTestChatsOnlyWhenTheDailyModelBudgetIsUsedUp() {
        when(expenses.spentSince(any(), eq(Provider.INFERENCE)))
                .thenReturn(new BigDecimal("0.99"), new BigDecimal("1.00"));

        assertThat(allowance.limitReachedFor(new AuthorId("chat"))).isEmpty();
        assertThat(allowance.limitReachedFor(new AuthorId("chat"))).contains("INFERENCE_BUDGET");
    }
}
