package zone.ancap.mechamises.answering.adapter;

import java.time.Clock;
import java.util.Map;
import org.jdbi.v3.core.Jdbi;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import zone.ancap.mechamises.answering.application.AnswerMentions;
import zone.ancap.mechamises.answering.application.AnsweringSettings;
import zone.ancap.mechamises.answering.application.Drafts;
import zone.ancap.mechamises.answering.application.HandleMention;
import zone.ancap.mechamises.answering.application.IgnoredMentions;
import zone.ancap.mechamises.answering.application.Inbox;
import zone.ancap.mechamises.answering.application.Literature;
import zone.ancap.mechamises.answering.application.MentionScreening;
import zone.ancap.mechamises.answering.application.MentionSource;
import zone.ancap.mechamises.answering.application.ReplyComposer;
import zone.ancap.mechamises.answering.application.ReplyPublisher;
import zone.ancap.mechamises.answering.application.ReviewDrafts;
import zone.ancap.mechamises.answering.domain.Language;
import zone.ancap.mechamises.audit.application.Expenses;
import zone.ancap.mechamises.inference.application.LanguageModel;
import zone.ancap.mechamises.knowledge.application.FindPassages;
import zone.ancap.mechamises.policy.domain.Limits;
import zone.ancap.mechamises.xaccount.adapter.XProperties;
import zone.ancap.mechamises.xaccount.application.Connections;
import zone.ancap.mechamises.xaccount.application.CurrentAccess;

/** Connects the answering context to the services it needs. */
@Configuration
@EnableConfigurationProperties({ModelProperties.class, AnsweringProperties.class, LimitProperties.class, XPrices.class})
class AnsweringConfiguration {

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
    ModelSettings.Provider modelSettings(ModelProperties properties, JdbiReplyPrompts replyPrompts) {
        return () -> properties.toSettings(replyPrompts.current());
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
    LimitCheck limitCheck(LimitProperties properties, Jdbi jdbi, Expenses expenses) {
        Limits limits = properties.toLimits();
        return new LimitCheck(() -> limits, jdbi, expenses, CLOCK);
    }

    @Bean
    XAccess xAccess(XProperties properties, Connections connections, CurrentAccess access) {
        return new XAccess(properties.apiUrl(), connections, access);
    }

    @Bean
    MentionSource mentionSource(XAccess x, XPrices prices, Connections connections, Expenses expenses) {
        return new XMentions(x, prices, connections, expenses, CLOCK);
    }

    @Bean
    ReplyPublisher replyPublisher(XAccess x, XPrices prices, Expenses expenses) {
        return new XReplies(x, prices, expenses, CLOCK);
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
                CLOCK);
    }

    @Bean
    AnswerMentions answerMentions(
            MentionSource source,
            Inbox inbox,
            LimitCheck limitCheck,
            Literature literature,
            HandleMention handleMention) {
        return new AnswerMentions(source, inbox, limitCheck, literature, handleMention);
    }
}
