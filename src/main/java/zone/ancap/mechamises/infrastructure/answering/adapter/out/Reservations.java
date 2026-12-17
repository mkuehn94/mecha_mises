package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.*;
import java.util.function.*;
import org.springframework.stereotype.Component;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.application.audit.port.out.*;
import zone.ancap.mechamises.application.inference.service.ModelUnavailableException;
import zone.ancap.mechamises.application.policy.port.in.Spending;
import zone.ancap.mechamises.domain.audit.Provider;
import zone.ancap.mechamises.domain.policy.Period;
import zone.ancap.mechamises.infrastructure.answering.config.XPrices;

/** One instance can reserve estimates in memory. Persist the actual expense before releasing. */
@Component
public class Reservations implements ModelBudget {
    private final Spending spending;
    private final Expenses expenses;
    private final Operations ops;
    private final Map<Provider, BigDecimal> held = new EnumMap<>(Provider.class);

    public Reservations(Spending spending, Expenses expenses, Operations ops) {
        this.spending = spending;
        this.expenses = expenses;
        this.ops = ops;
    }

    public <T> T reserveModel(Supplier<T> request) {
        var p = spending.current();
        if (!hold(Provider.INFERENCE, p.inferenceBudget(), p.modelReserve()))
            throw new ModelUnavailableException("Inference paused or budget exhausted");
        try {
            return request.get();
        } finally {
            release(Provider.INFERENCE, p.modelReserve());
        }
    }

    public <T> T x(Function<XPrices, BigDecimal> cost, Function<XPrices, T> request) {
        var p = spending.current();
        var prices = new XPrices(p.ownRead(), p.otherPost(), p.reply());
        var estimate = cost.apply(prices);
        if (!hold(Provider.X, p.xBudget(), estimate))
            throw new ServiceUnavailableException("X paused or insufficient budget", null);
        try {
            return request.apply(prices);
        } finally {
            release(Provider.X, estimate);
        }
    }

    private synchronized boolean hold(Provider provider, BigDecimal budget, BigDecimal estimate) {
        if (ops.current().stopped()) return false;
        var total = held.getOrDefault(provider, BigDecimal.ZERO).add(estimate);
        var paid = expenses.spentSince(Period.DAY.startOf(Clock.systemUTC().instant()), provider);
        if (paid.add(total).compareTo(budget) > 0) return false;
        held.put(provider, total);
        return true;
    }

    private synchronized void release(Provider p, BigDecimal amount) {
        held.put(p, held.get(p).subtract(amount));
    }
}
