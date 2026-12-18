package zone.ancap.mechamises.infrastructure.inference.adapter.out;

import com.openai.core.JsonValue;
import com.openai.errors.OpenAIServiceException;
import com.openai.models.completions.CompletionUsage;
import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import zone.ancap.mechamises.application.inference.port.out.LanguageModel;
import zone.ancap.mechamises.application.inference.service.IncompleteAnswerException;
import zone.ancap.mechamises.application.inference.service.ModelUnavailableException;
import zone.ancap.mechamises.domain.inference.Completion;
import zone.ancap.mechamises.domain.inference.ModelRequest;
import zone.ancap.mechamises.infrastructure.inference.config.InferenceProperties;

/** Reaches a model service that speaks the OpenAI protocol, through Spring AI. */
public class OpenAiLanguageModel implements LanguageModel {

    private static final Logger log = LoggerFactory.getLogger(OpenAiLanguageModel.class);

    private final OpenAiChatModel chatModel;

    private final Supplier<Map<String, Object>> routing;

    public OpenAiLanguageModel(InferenceProperties properties) {
        this(properties, properties::blockedProviders);
    }

    public OpenAiLanguageModel(InferenceProperties properties, Supplier<List<String>> blocked) {
        this.routing = routingFor(properties.baseUrl(), blocked);
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .baseUrl(properties.baseUrl().toString())
                .apiKey(properties.apiKey())
                .timeout(properties.timeout())
                // When and whether to try again is decided in one place, by the caller.
                .maxRetries(0)
                .build();
        this.chatModel = OpenAiChatModel.builder()
                .options(options)
                .httpClientBuilderCustomizer(client -> client.interceptor(new AnswerCheck()))
                .build();
    }

    /** A field of Surplus Intelligence, which passes each request on to one of several providers. */
    static Supplier<Map<String, Object>> routingFor(URI baseUrl, Supplier<List<String>> providers) {
        if (!"api.surplusintelligence.ai".equalsIgnoreCase(baseUrl.getHost())) return Map::of;
        return () -> {
            var blocked = providers.get();
            return blocked.isEmpty() ? Map.of() : Map.of("providers_blocked", blocked);
        };
    }

    @Override
    public Completion complete(ModelRequest request) {
        Completion completion = toCompletion(call(request));
        log.info(
                "{} by {}: {} tokens in, {} tokens out, ${}",
                request.purpose(),
                request.model(),
                completion.inputTokens(),
                completion.outputTokens(),
                completion.costInUsd().toPlainString());
        return completion;
    }

    private ChatResponse call(ModelRequest request) {
        OpenAiChatOptions options = chatModel
                .getOptions()
                .mutate()
                .extraBody(routing.get())
                .model(request.model())
                .maxTokens(request.maxOutputTokens())
                .build();
        Prompt prompt = new Prompt(
                List.of(new SystemMessage(request.instructions()), new UserMessage(request.input())), options);
        try {
            return chatModel.call(prompt);
        } catch (IncompleteAnswerException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ModelUnavailableException(diagnostic(e));
        }
    }

    // SDK messages may include credentials, user text or the entire response.
    private static String diagnostic(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof OpenAIServiceException service) return refusal(service.statusCode());
            if (cause instanceof java.net.SocketTimeoutException) return "Provider timeout";
            if (cause instanceof java.io.IOException) return "Connection failed. Check provider URL and network";
        }
        return "Invalid chat completion. Check model compatibility";
    }

    private static String refusal(int status) {
        String hint = switch (status) {
            case 400, 422 -> "Check model and request parameters";
            case 401 -> "Check provider API key";
            case 402 -> "Check provider credit";
            case 403 -> "Check model access and key permissions";
            case 404 -> "Check base URL and model ID";
            case 429 -> "Check rate limit and quota";
            default -> "Provider rejected request";
        };
        return "HTTP " + status + " · " + hint;
    }

    private static Completion toCompletion(ChatResponse response) {
        if (response.getResult() == null) {
            throw new ModelUnavailableException("Provider returned no answer");
        }
        String text = response.getResult().getOutput().getText();
        Usage usage = response.getMetadata().getUsage();
        return new Completion(
                text == null ? "" : text, usage.getPromptTokens(), usage.getCompletionTokens(), costOf(usage));
    }

    /** Reads the cost field that Surplus Intelligence adds to the usage. Other services do not send it. */
    private static BigDecimal costOf(Usage usage) {
        if (usage.getNativeUsage() instanceof CompletionUsage nativeUsage) {
            JsonValue cost = nativeUsage._additionalProperties().get("cost");
            if (cost != null && cost.asNumber().isPresent()) {
                return new BigDecimal(cost.asNumber().get().toString());
            }
        }
        log.warn("The model service did not say what a call cost, so the model budget cannot count it");
        return BigDecimal.ZERO;
    }
}
