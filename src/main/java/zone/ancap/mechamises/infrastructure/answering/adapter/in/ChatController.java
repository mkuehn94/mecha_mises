package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import java.security.Principal;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;
import org.jdbi.v3.core.Jdbi;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.application.answering.service.SimulateMention;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ChatHistory;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ChatHistory.Conversation;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ChatHistory.Message;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ChatReview;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ChatSteps;

@Controller
class ChatController {
    private final ChatHistory history;
    private final SimulateMention bot;
    private final Jdbi db;
    private final Operations operations;

    private final ChatReview reviews;

    ChatController(ChatHistory history, SimulateMention bot, Jdbi db, Operations operations, ChatReview reviews) {
        this.reviews = reviews;
        this.history = history;
        this.bot = bot;
        this.db = db;
        this.operations = operations;
    }

    record Question(String text, Language language, String parent) {}

    record Decision(String text, boolean deny) {}

    record Start(boolean automatic) {}

    @GetMapping("/chat")
    String chat(Principal operator, @RequestParam(required = false) UUID id, Model model) {
        var all = conversations(operator);
        model.addAttribute("chats", all);
        if (id != null || !all.isEmpty()) {
            Conversation current = id == null ? all.getFirst() : history.require(operator.getName(), id.toString());
            model.addAttribute("chat", current);
            model.addAttribute("messages", history.messages(current));
        }
        return "chat";
    }

    @GetMapping("/api/v1/chat")
    @ResponseBody
    List<Conversation> conversations(Principal operator) {
        return history.conversations(operator.getName());
    }

    @PostMapping("/chat")
    String create(@RequestParam(defaultValue = "false") boolean automatic, Principal operator) {
        return back(history.create(operator.getName(), automatic));
    }

    @PostMapping("/api/v1/chat")
    @ResponseBody
    Conversation begin(@RequestBody Start start, Principal operator) {
        String owner = operator.getName();
        return history.require(owner, history.create(owner, start.automatic()));
    }

    @GetMapping("/api/v1/chat/{id}")
    @ResponseBody
    List<Message> messages(@PathVariable UUID id, Principal operator) {
        return history.messages(history.require(operator.getName(), id.toString()));
    }

    @PostMapping("/chat/{id}/ask")
    String ask(@PathVariable UUID id, Question question, Principal operator) {
        send(id, question, operator);
        return back(id.toString());
    }

    @PostMapping("/api/v1/chat/{id}/ask")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void send(@PathVariable UUID id, @RequestBody Question question, Principal operator) {
        var chat = history.require(operator.getName(), id.toString());
        String messageId = "test-" + UUID.randomUUID();
        var mention = SimulateMention.mention(
                messageId,
                chat.id(),
                question.text(),
                Optional.ofNullable(question.language()),
                history.parent(chat, question.parent()));
        history.start(chat, mention);
        SimulateMention.Result outcome;
        try {
            outcome = bot.ask(mention, chat.automatic(), new ChatSteps(db, messageId, operations));
        } catch (ServiceUnavailableException e) {
            outcome = new SimulateMention.Result("failed", null, e.getMessage(), List.of());
        } catch (RuntimeException e) {
            history.finish(messageId, new SimulateMention.Result("failed", null, "Processing failed", List.of()));
            throw e;
        }
        history.finish(messageId, outcome);
    }

    @PostMapping("/chat/{id}/{message}/review")
    String modelReview(@PathVariable UUID id, @PathVariable String message, Principal operator) {
        evaluate(id, message, operator);
        return back(id.toString());
    }

    @PostMapping("/api/v1/chat/{id}/{message}/review")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void evaluate(@PathVariable UUID id, @PathVariable String message, Principal operator) {
        reviews.check(
                history.require(operator.getName(), id.toString()), message, new ChatSteps(db, message, operations));
    }

    @PostMapping("/chat/{id}/{message}/decide")
    String review(@PathVariable UUID id, @PathVariable String message, Decision decision, Principal operator) {
        decide(id, message, decision, operator);
        return back(id.toString());
    }

    @PostMapping("/api/v1/chat/{id}/{message}/decide")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void decide(
            @PathVariable UUID id, @PathVariable String message, @RequestBody Decision decision, Principal operator) {
        var chat = history.require(operator.getName(), id.toString());
        history.decide(chat, message, decision.deny() ? null : bot.checkedReply(decision.text()));
    }

    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    void missing() {}

    @ExceptionHandler(ConcurrentModificationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    void alreadyAnswered() {}

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    void invalid() {}

    private static String back(String id) {
        return "redirect:/chat?id=" + id;
    }
}
