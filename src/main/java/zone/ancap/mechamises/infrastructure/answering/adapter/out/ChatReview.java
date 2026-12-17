package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.util.List;
import org.springframework.stereotype.Component;
import zone.ancap.mechamises.application.answering.port.out.Cases;
import zone.ancap.mechamises.application.answering.service.SimulateMention;
import zone.ancap.mechamises.application.answering.service.SimulateMention.Result;
import zone.ancap.mechamises.application.knowledge.service.QueryContext;
import zone.ancap.mechamises.domain.answering.UnacceptableReplyException;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ChatHistory.Conversation;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ChatHistory.Flagged;

/** Explicit checks can suggest a reply only in the requesting operator's test conversation. */
@Component
public record ChatReview(ChatHistory history, Cases policies, ModelReviewer reviewer, SimulateMention bot) {
    public void check(Conversation chat, String id, ChatSteps steps) {
        var item = history.claim(chat, id);
        Result result;
        try {
            result = ScopedValue.where(QueryContext.TEST, true).call(() -> evaluate(item, steps));
        } catch (UnacceptableReplyException invalid) {
            result = defer(item, "INVALID_REPLY");
        } catch (RuntimeException failure) {
            result = defer(item, "UNAVAILABLE");
        }
        history.finish(id, result);
    }

    private Result evaluate(Flagged item, ChatSteps steps) {
        var policy = policies.policy(item.reason());
        if (policies.spent(item.reason()).compareTo(policy.dailyLimit()) >= 0) return defer(item, "LIMIT_REACHED");
        var evaluation = reviewer.evaluate(item.mention(), "", item.detail(), policy, steps);
        if (!evaluation.supported()) return defer(item, "DEFER");
        return new Result(
                "pending",
                bot.checkedReply(evaluation.reply()),
                evaluation.model() + " · " + evaluation.explanation(),
                evaluation.sources());
    }

    private static Result defer(Flagged item, String reason) {
        return new Result("review", null, item.reason() + " · " + item.detail() + " · " + reason, List.of());
    }
}
