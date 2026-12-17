package zone.ancap.mechamises.application.answering.service;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiConsumer;
import zone.ancap.mechamises.application.answering.port.out.Inbox;
import zone.ancap.mechamises.application.answering.port.out.Literature;
import zone.ancap.mechamises.application.answering.port.out.MentionSource;
import zone.ancap.mechamises.application.answering.port.out.ReadingAllowance;
import zone.ancap.mechamises.application.xaccount.service.AccountSession;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Mention;
import zone.ancap.mechamises.domain.answering.PostId;

/**
 * Use case: one round of looking for new mentions and handling them.
 *
 * <p>The order keeps the bot from spending money during an outage. The wiki is checked first, which is free. Mentions
 * left over from an earlier round come next. Only when they are done does the bot pay for reading new ones.
 */
public class AnswerMentions {

    private final MentionSource source;
    private final Inbox inbox;
    private final ReadingAllowance allowance;
    private final Literature literature;
    private final BiConsumer<Mention, EnumSet<Language>> handleMention;

    public AnswerMentions(
            MentionSource source,
            Inbox inbox,
            ReadingAllowance allowance,
            Literature literature,
            BiConsumer<Mention, EnumSet<Language>> handleMention) {
        this.source = source;
        this.inbox = inbox;
        this.allowance = allowance;
        this.literature = literature;
        this.handleMention = handleMention;
    }

    /**
     * Runs one round.
     *
     * @throws ServiceUnavailableException if an outside service is down; the next round continues where this one stopped
     */
    public void run() {
        try (var session = AccountSession.use()) {
            if (!source.isConnected()) {
                return;
            }
            var available = literature.checkAvailable();
            var attempted = new HashSet<PostId>();
            handleWaitingMentions(attempted, available);
            if (!available.isEmpty() && allowance.mayRead()) {
                source.fetch();
                handleWaitingMentions(attempted, available);
            }
        }
    }

    private void handleWaitingMentions(Set<PostId> attempted, EnumSet<Language> available) {
        for (var mention : inbox.waiting()) {
            if (attempted.add(mention.id())) handleMention.accept(mention, available);
        }
    }
}
