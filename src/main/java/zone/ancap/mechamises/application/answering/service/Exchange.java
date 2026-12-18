package zone.ancap.mechamises.application.answering.service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.stream.Stream;
import zone.ancap.mechamises.domain.answering.PostText;

/** One question in a test conversation and the answer to it. */
public record Exchange(String question, String answer) {

    /**
     * Writes down a conversation, oldest post first. If it is too long, the oldest posts are left out, because a
     * follow-up question is most likely about the latest ones.
     */
    public static PostText transcript(List<Exchange> newestFirst, int maxLength) {
        Deque<String> lines = new ArrayDeque<>();
        int length = 0;
        for (String line :
                newestFirst.stream().flatMap(Exchange::newestLineFirst).toList()) {
            length += new PostText(line).length() + 1;
            if (length > maxLength && !lines.isEmpty()) {
                break;
            }
            lines.addFirst(line);
        }
        return new PostText(String.join("\n", lines));
    }

    private Stream<String> newestLineFirst() {
        return Stream.of("Mecha Mises: " + answer, "User: " + question);
    }
}
