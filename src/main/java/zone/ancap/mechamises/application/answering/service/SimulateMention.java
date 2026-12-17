package zone.ancap.mechamises.application.answering.service;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import zone.ancap.mechamises.application.answering.port.out.ProcessingSteps;
import zone.ancap.mechamises.application.knowledge.service.QueryContext;
import zone.ancap.mechamises.domain.answering.AuthorId;
import zone.ancap.mechamises.domain.answering.IgnoreReason;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Mention;
import zone.ancap.mechamises.domain.answering.ParentPost;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.PostText;
import zone.ancap.mechamises.domain.answering.ReplyText;
import zone.ancap.mechamises.domain.answering.Source;

/** Shares screening and generation with live mentions but has no route to a publisher. */
public record SimulateMention(PrepareAnswer answers, AnsweringSettings.Provider settings) {
    private static final Pattern GERMAN = Pattern.compile(
            "(?iu)[äöüß]|\\b(wer|wann|wo|wie|warum|weshalb|wieso|welche|ist|sind|kann|der|das|ein|eine|und|oder|für|gibt|nicht|bitte|erkläre)\\b");
    private static final Pattern HANDLE = Pattern.compile("(?i)@mecha_mises\\b");

    public record Result(String status, String text, String reason, List<Source> sources) {}

    public static Mention mention(
            String id, String author, String question, Optional<Language> language, Optional<ParentPost> parent) {
        if (question == null || question.isBlank() || question.length() > 25000)
            throw new IllegalArgumentException("Invalid question");
        String text = HANDLE.matcher(question).find() ? question : "@mecha_mises " + question;
        Language target =
                language.orElseGet(() -> GERMAN.matcher(question).find() ? Language.GERMAN : Language.ENGLISH);
        return new Mention(new PostId(id), new AuthorId(author), new PostText(text), target, parent, true);
    }

    public Result ask(Mention mention, boolean automatic, ProcessingSteps steps) {
        var result = ScopedValue.where(QueryContext.TEST, true)
                .call(() -> answers.prepare(mention, settings.current(), steps));
        return switch (result) {
            case Composition.Written(var text, var sources) ->
                new Result(automatic ? "answered" : "pending", text.value(), null, sources);
            case Composition.Failed(var rejection) -> refused(rejection);
        };
    }

    public String checkedReply(String text) {
        return ReplyText.fitting(text, settings.current().maxReplyLength()).value();
    }

    private static Result refused(Rejection rejection) {
        boolean needsReview = rejection.reason() == IgnoreReason.NO_SOURCE_FOUND
                || rejection.reason() == IgnoreReason.NO_ACCEPTABLE_REPLY;
        return new Result(
                needsReview ? "review" : "ignored",
                null,
                rejection.reason().name() + " · " + rejection.detail(),
                List.of());
    }
}
