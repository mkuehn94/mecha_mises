package zone.ancap.mechamises.infrastructure.answering.config;

import java.time.Clock;
import java.util.Map;
import org.jdbi.v3.core.Jdbi;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.application.answering.port.out.Drafts;
import zone.ancap.mechamises.application.answering.port.out.IgnoredMentions;
import zone.ancap.mechamises.application.answering.port.out.Inbox;
import zone.ancap.mechamises.application.answering.port.out.Literature;
import zone.ancap.mechamises.application.answering.port.out.MentionSource;
import zone.ancap.mechamises.application.answering.port.out.ReplyPublisher;
import zone.ancap.mechamises.application.answering.service.AnswerMentions;
import zone.ancap.mechamises.application.answering.service.AnsweringSettings;
import zone.ancap.mechamises.application.answering.service.HandleMention;
import zone.ancap.mechamises.application.answering.service.MentionScreening;
import zone.ancap.mechamises.application.answering.service.ReplyComposer;
import zone.ancap.mechamises.application.answering.service.ReviewDrafts;
import zone.ancap.mechamises.application.audit.port.out.Expenses;
import zone.ancap.mechamises.application.inference.port.in.ModelSelection;
import zone.ancap.mechamises.application.inference.port.out.LanguageModel;
import zone.ancap.mechamises.application.knowledge.service.FindPassages;
import zone.ancap.mechamises.application.xaccount.port.out.Connections;
import zone.ancap.mechamises.application.xaccount.service.CurrentAccess;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.JdbiAnsweringSettings;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.JdbiDrafts;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.JdbiIgnoredMentions;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.JdbiInbox;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.JdbiReplyPrompts;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.JdbiSteps;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.LimitCheck;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ModelJobs;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ModelSettings;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.WikiLiterature;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.XAccess;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.XMentions;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.XReplies;
import zone.ancap.mechamises.infrastructure.xaccount.config.XProperties;

/** Connects the answering context to the services it needs. */
@Configuration
@EnableConfigurationProperties({ModelProperties.class, AnsweringProperties.class, LimitProperties.class, XPrices.class})
public class AnsweringConfiguration {

    private static final Clock CLOCK = Clock.systemUTC();

    @Bean
    Literature literature(
            @Qualifier("germanPassages") FindPassages germanPassages,
            @Qualifier("englishPassages") FindPassages englishPassages) {
        return new WikiLiterature(Map.of(Language.GERMAN, germanPassages, Language.ENGLISH, englishPassages));
    }

    @Bean
    JdbiReplyPrompts replyPrompts(ModelProperties properties, Jdbi jdbi) {
        return new JdbiReplyPrompts(properties.replyPrompts(), jdbi, CLOCK);
    }

    @Bean
    ModelSettings.Provider modelSettings(
            zone.ancap.mechamises.application.inference.port.in.ModelPreferences preferences,
            JdbiReplyPrompts replyPrompts,
            ModelSelection selection) {
        return () -> {
            var instructions = preferences.current();
            var models = selection.current().models();
            return new ModelSettings(
                    new ModelSettings.Job(models.classification(), instructions.classification()),
                    new ModelSettings.Job(models.searchTerms(), instructions.searchTerms()),
                    new ModelSettings.Job(
                            models.reply(),
                            zone.ancap.mechamises.infrastructure.answering.adapter.out.ReplyPrompt.joined(
                                    replyPrompts.current())));
        };
    }

    @Bean
    ModelJobs modelJobs(LanguageModel model, ModelSettings.Provider settings) {
        return new ModelJobs(model, settings);
    }

    @Bean
    Drafts drafts(Jdbi jdbi) {
        return new JdbiDrafts(jdbi);
    }

    @Bean
    IgnoredMentions ignoredMentions(Jdbi jdbi) {
        return new JdbiIgnoredMentions(jdbi);
    }

    @Bean
    JdbiInbox inbox(Jdbi jdbi) {
        return new JdbiInbox(jdbi, CLOCK);
    }

    @Bean
    LimitCheck limitCheck(
            zone.ancap.mechamises.application.policy.port.in.Spending spending, Jdbi jdbi, Expenses expenses) {

        return new LimitCheck(() -> spending.current().limits(), jdbi, expenses, CLOCK);
    }

    @Bean
    XAccess xAccess(XProperties properties, Connections connections, CurrentAccess access) {
        return new XAccess(properties.apiUrl(), connections, access);
    }

    @Bean
    MentionSource mentionSource(
            Operations ops,
            XAccess x,
            zone.ancap.mechamises.infrastructure.answering.adapter.out.Reservations prices,
            Connections connections,
            Expenses expenses,
            Jdbi db,
            JdbiInbox inbox,
            LimitCheck limits) {
        return new zone.ancap.mechamises.infrastructure.answering.adapter.out.PagedMentions(
                new XMentions(x, prices, connections, expenses, CLOCK), db, inbox, limits, CLOCK, ops);
    }

    @Bean
    JdbiSteps processingSteps(Jdbi db) {
        return new JdbiSteps(db, CLOCK);
    }

    @Bean
    ReplyPublisher replyPublisher(
            JdbiSteps steps,
            Operations ops,
            XAccess x,
            zone.ancap.mechamises.infrastructure.answering.adapter.out.Reservations prices,
            Expenses expenses,
            Jdbi db,
            LimitCheck limits) {
        return new zone.ancap.mechamises.infrastructure.answering.adapter.out.LiveDelivery(
                new XReplies(x, prices, expenses, CLOCK, db, limits, ops), ops, db, CLOCK, steps);
    }

    @Bean
    ReviewDrafts reviewDrafts(Drafts drafts, ReplyPublisher publisher, AnsweringSettings.Provider settings) {
        return new ReviewDrafts(drafts, publisher, settings, CLOCK);
    }

    @Bean
    JdbiAnsweringSettings answeringSettings(AnsweringProperties properties, Jdbi jdbi) {
        return new JdbiAnsweringSettings(properties.toValues(), jdbi, CLOCK);
    }

    @Bean
    HandleMention handleMention(
            JdbiSteps steps,
            LimitCheck limitCheck,
            ModelJobs modelJobs,
            Literature literature,
            Drafts drafts,
            IgnoredMentions ignoredMentions,
            JdbiInbox inbox,
            AnsweringSettings.Provider settings) {
        return new HandleMention(
                new MentionScreening(limitCheck, modelJobs),
                new ReplyComposer(modelJobs, literature, modelJobs),
                drafts,
                ignoredMentions,
                inbox,
                settings,
                CLOCK,
                steps);
    }

    @Bean
    AnswerMentions answerMentions(
            MentionSource source,
            Inbox inbox,
            LimitCheck limitCheck,
            Literature literature,
            HandleMention handleMention,
            Operations ops,
            ReviewDrafts review,
            Jdbi db,
            IgnoredMentions ignored) {
        return new AnswerMentions(
                source,
                inbox,
                limitCheck,
                literature,
                new zone.ancap.mechamises.infrastructure.answering.adapter.out.LiveInbox(
                        ops, handleMention, review, db, ignored, CLOCK));
    }
}
