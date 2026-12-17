package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.application.audit.port.out.Expenses;
import zone.ancap.mechamises.application.inference.service.ModelUnavailableException;
import zone.ancap.mechamises.infrastructure.answering.config.LimitProperties;
import zone.ancap.mechamises.infrastructure.answering.config.XPrices;
import zone.ancap.mechamises.infrastructure.audit.adapter.out.JdbiExpenses;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class ReservationsTest {
    static Reservations forTest(Expenses expenses) {
        var db = TestDatabase.create();
        var ops = new JdbiOperations(db, true, Duration.ofMinutes(1), Duration.ofHours(1));
        var limits = new LimitProperties(10, 100, 3, Duration.ofMinutes(1), 50, new BigDecimal("0.01"), BigDecimal.ONE);
        var spending = new JdbiSpending(
                db, limits, new XPrices(new BigDecimal("0.001"), new BigDecimal("0.005"), new BigDecimal("0.01")));
        spending.update(spending.current(), "admin");
        return new Reservations(spending, expenses, ops);
    }

    @Test
    void cannotSpendReservedMoneyTwice() {
        var budget = forTest(new JdbiExpenses(TestDatabase.create()));
        assertThatThrownBy(() -> budget.reserveModel(() -> budget.reserveModel(() -> true)))
                .isInstanceOf(ModelUnavailableException.class);
        assertThat(budget.reserveModel(() -> true)).isTrue();
        assertThatThrownBy(() -> budget.x(p -> BigDecimal.ONE, p -> budget.x(q -> q.reply(), q -> true)))
                .isInstanceOf(ServiceUnavailableException.class);
        assertThat(budget.<Boolean>x(p -> BigDecimal.ONE, p -> true)).isTrue();
    }
}
