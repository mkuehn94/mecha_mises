package zone.ancap.mechamises.infrastructure.inference.adapter.out;

import java.io.IOException;
import java.math.BigDecimal;
import okhttp3.Interceptor;
import okhttp3.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import zone.ancap.mechamises.application.inference.service.IncompleteAnswerException;

/**
 * Refuses answers that broke off. The model service reports them as a success, and only the raw answer shows which
 * provider sent them, so they are logged here, before the client library takes them apart.
 */
public class AnswerCheck implements Interceptor {

    private static final Logger log = LoggerFactory.getLogger(AnswerCheck.class);

    private static final long MOST_BYTES = 1_000_000;
    private static final int MOST_LOGGED_CHARACTERS = 4000;

    private final JsonMapper json = new JsonMapper();

    @Override
    public Response intercept(Chain chain) throws IOException {
        Response response = chain.proceed(chain.request());
        if (response.isSuccessful()) {
            try {
                check(response.peekBody(MOST_BYTES).string().strip());
            } catch (IOException | RuntimeException e) {
                response.close();
                throw e;
            }
        }
        return response;
    }

    private void check(String body) {
        JsonNode answer = read(body);
        JsonNode choice = answer.at("/choices/0");
        // Anything that is not an answer at all is left to the client library, which reports it as an error.
        if (choice.isMissingNode() || isComplete(choice)) {
            return;
        }
        log.warn("An answer of the model service broke off: {}", shortened(body));
        throw new IncompleteAnswerException(
                "The model service sent an incomplete answer, finish_reason: " + choice.path("finish_reason"),
                answer.at("/usage/cost").asDecimal(BigDecimal.ZERO));
    }

    private static boolean isComplete(JsonNode choice) {
        return choice.path("finish_reason").asString("").equals("stop")
                && !choice.at("/message/content").asString("").isBlank();
    }

    private JsonNode read(String body) {
        try {
            return json.readTree(body);
        } catch (JacksonException e) {
            return json.missingNode();
        }
    }

    /** Leaves out the middle, because the interesting parts are at both ends. */
    private static String shortened(String body) {
        if (body.length() <= MOST_LOGGED_CHARACTERS) {
            return body;
        }
        int half = MOST_LOGGED_CHARACTERS / 2;
        return body.substring(0, half) + " [...] " + body.substring(body.length() - half);
    }
}
