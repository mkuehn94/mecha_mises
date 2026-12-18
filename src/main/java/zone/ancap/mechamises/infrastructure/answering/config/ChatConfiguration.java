package zone.ancap.mechamises.infrastructure.answering.config;

import org.jdbi.v3.core.Jdbi;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import zone.ancap.mechamises.application.answering.port.out.Literature;
import zone.ancap.mechamises.application.answering.service.AnsweringSettings;
import zone.ancap.mechamises.application.answering.service.MentionScreening;
import zone.ancap.mechamises.application.answering.service.PrepareAnswer;
import zone.ancap.mechamises.application.answering.service.ReplyComposer;
import zone.ancap.mechamises.application.answering.service.SimulateMention;
import zone.ancap.mechamises.application.audit.port.out.Expenses;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ChatAllowance;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ModelJobs;

@Configuration
class ChatConfiguration {
    @Bean
    ApplicationRunner closeInterruptedChats(Jdbi db) {
        return ignored -> db.useTransaction(h -> {
            h.execute("UPDATE test_step SET status='interrupted' WHERE status='running'");
            h.execute("UPDATE test_message SET status='failed', reason='Interrupted' WHERE status='running'");
        });
    }

    @Bean
    SimulateMention simulateMention(
            Expenses expenses,
            LimitProperties properties,
            ModelJobs jobs,
            Literature literature,
            AnsweringSettings.Provider settings) {
        var screening = new MentionScreening(
                new ChatAllowance(expenses, properties.toLimits().dailyInferenceBudget()), jobs);
        return new SimulateMention(new PrepareAnswer(screening, new ReplyComposer(jobs, literature, jobs)), settings);
    }
}
