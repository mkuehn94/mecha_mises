package zone.ancap.mechamises.application.answering.service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import zone.ancap.mechamises.application.answering.port.out.DraftAllowance;
import zone.ancap.mechamises.application.answering.port.out.Drafts;
import zone.ancap.mechamises.application.answering.port.out.FailedTries;
import zone.ancap.mechamises.application.answering.port.out.IgnoredMentions;
import zone.ancap.mechamises.application.answering.port.out.Literature;
import zone.ancap.mechamises.application.answering.port.out.MentionClassifier;
import zone.ancap.mechamises.application.answering.port.out.ReplyWriter;
import zone.ancap.mechamises.application.answering.port.out.SearchTermFinder;
import zone.ancap.mechamises.domain.answering.AuthorId;
import zone.ancap.mechamises.domain.answering.Draft;
import zone.ancap.mechamises.domain.answering.DraftId;
import zone.ancap.mechamises.domain.answering.IgnoredMention;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Operator;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.Question;
import zone.ancap.mechamises.domain.answering.Source;

/** Stands in for everything outside the use case, and remembers which paid services were called, in order. */
class FakeServices
        implements MentionClassifier,
                SearchTermFinder,
                Literature,
                ReplyWriter,
                DraftAllowance,
                Drafts,
                IgnoredMentions,
                FailedTries {

    final List<String> paidCalls = new ArrayList<>();
    final List<Draft> drafts = new ArrayList<>();
    final List<IgnoredMention> ignored = new ArrayList<>();
    final List<Question> questionsClassified = new ArrayList<>();
    final List<Question> questionsAnswered = new ArrayList<>();
    final List<String> problemsReported = new ArrayList<>();
    final Deque<String> textsToWrite = new ArrayDeque<>();

    final Map<PostId, Integer> failedTries = new HashMap<>();

    final List<String> deferred = new ArrayList<>();

    @Override
    public void defer(PostId mention, String reason) {
        deferred.add(reason);
    }

    boolean wikiIsDown;
    boolean modelIsDown;
    boolean serious = true;
    boolean sourcesAnswerTheQuestion = true;
    Optional<String> limitReached = Optional.empty();
    List<Source> sources = List.of(new Source("Power and Market", "Taxation is a coercive levy."));
    Language languageSearched;
    List<String> searches = List.of("taxation theft");
    String searchThatFails;
    final Map<String, List<Source>> sourcesBySearch = new HashMap<>();

    @Override
    public boolean isSerious(Question opening) {
        paidCalls.add("classify");
        questionsClassified.add(opening);
        return serious;
    }

    @Override
    public List<String> searchesFor(Question question) {
        if (modelIsDown) {
            throw new ServiceUnavailableException("model", null);
        }
        paidCalls.add("find search terms");
        return searches;
    }

    java.util.EnumSet<Language> available = java.util.EnumSet.allOf(Language.class);
    Language failsDuringSearch;

    @Override
    public java.util.EnumSet<Language> checkAvailable() {
        if (wikiIsDown) {
            throw new ServiceUnavailableException("wiki", null);
        }
        return available.clone();
    }

    @Override
    public List<Source> find(String searchTerms, Language language) {
        if (language == failsDuringSearch || searchTerms.equals(searchThatFails))
            throw new Literature.Outage(language, null);
        languageSearched = language;
        return sourcesBySearch.getOrDefault(searchTerms, sources);
    }

    @Override
    public Optional<String> write(Question question, List<Source> sources, int maxLength) {
        paidCalls.add("write");
        questionsAnswered.add(question);
        return sourcesAnswerTheQuestion ? Optional.of(textsToWrite.remove()) : Optional.empty();
    }

    @Override
    public Optional<String> rewrite(
            Question question, List<Source> sources, int maxLength, String rejectedText, String problem) {
        paidCalls.add("rewrite");
        problemsReported.add(problem);
        return sourcesAnswerTheQuestion ? Optional.of(textsToWrite.remove()) : Optional.empty();
    }

    @Override
    public Optional<String> limitReachedFor(AuthorId author) {
        return limitReached;
    }

    @Override
    public int add(PostId mention) {
        return failedTries.merge(mention, 1, Integer::sum);
    }

    private final Set<UUID> attempted = new HashSet<>();

    @Override
    public boolean claim(UUID requestId, Draft draft, Operator operator, boolean retry) {
        return attempted.add(requestId);
    }

    @Override
    public void save(Draft draft) {
        drafts.removeIf(old -> old.id().equals(draft.id()));
        drafts.add(draft);
    }

    @Override
    public List<Draft> open() {
        return drafts.stream()
                .filter(draft -> draft.status() instanceof Draft.Status.Pending
                        || draft.status() instanceof Draft.Status.Approved)
                .toList();
    }

    @Override
    public List<Draft> finished(int most) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Optional<Draft> find(DraftId id) {
        return drafts.stream().filter(draft -> draft.id().equals(id)).findFirst();
    }

    @Override
    public boolean existsFor(PostId mention) {
        return drafts.stream().anyMatch(draft -> draft.mention().equals(mention));
    }

    @Override
    public void save(IgnoredMention ignoredMention) {
        ignored.add(ignoredMention);
    }

    @Override
    public List<IgnoredMention> recent(int most) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean contains(PostId mention) {
        return ignored.stream().anyMatch(entry -> entry.mention().equals(mention));
    }
}
