package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import java.security.Principal;
import java.util.ConcurrentModificationException;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import zone.ancap.mechamises.application.answering.service.PostingRefusedException;
import zone.ancap.mechamises.application.answering.service.ReviewDrafts;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.domain.answering.DraftId;
import zone.ancap.mechamises.domain.answering.IllegalDraftTransitionException;
import zone.ancap.mechamises.domain.answering.Operator;
import zone.ancap.mechamises.domain.answering.UnacceptableReplyException;

@RestController
@RequestMapping("/api/v1/drafts/{id}")
class DraftDecisionsApi {
    private final ReviewDrafts review;

    DraftDecisionsApi(ReviewDrafts review) {
        this.review = review;
    }

    record Edit(int version, String text) {}

    record Decision(int version, boolean retry) {}

    @PostMapping("/edit")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void edit(@PathVariable UUID id, @RequestBody Edit edit, Principal principal) {
        review.edit(new DraftId(id), new Operator(principal.getName()), edit.version(), edit.text());
    }

    @PostMapping("/post")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void post(
            @PathVariable UUID id,
            @RequestHeader("Idempotency-Key") UUID requestId,
            @RequestBody Decision request,
            Principal principal) {
        review.requestPublication(
                new DraftId(id), new Operator(principal.getName()), request.version(), requestId, request.retry());
    }

    @PostMapping("/deny")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deny(@PathVariable UUID id, @RequestBody Decision request, Principal principal) {
        review.deny(new DraftId(id), new Operator(principal.getName()), request.version());
    }

    @ExceptionHandler(UnacceptableReplyException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    void invalid() {}

    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    void unknown() {}

    @ExceptionHandler({
        ConcurrentModificationException.class,
        IllegalDraftTransitionException.class,
        PostingRefusedException.class
    })
    @ResponseStatus(HttpStatus.CONFLICT)
    void conflict() {}

    @ExceptionHandler(ServiceUnavailableException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    void unavailable() {}
}
