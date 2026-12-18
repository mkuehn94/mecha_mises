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

/** Detect incomplete completions before the SDK discards the raw finish reason. */
public class AnswerCheck implements Interceptor {

    private static final Logger log = LoggerFactory.getLogger(AnswerCheck.class);

    private static final long MOST_BYTES = 1_000_000;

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
        log.warn("The model service returned an incomplete answer");
        throw new IncompleteAnswerException(
                "length".equals(choice.path("finish_reason").asString(""))
                        ? "Model reached its output limit"
                        : "Incomplete model response",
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
}
