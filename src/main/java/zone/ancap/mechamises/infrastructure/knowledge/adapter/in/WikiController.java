package zone.ancap.mechamises.infrastructure.knowledge.adapter.in;

import java.net.URI;
import java.security.Principal;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import zone.ancap.mechamises.application.knowledge.service.QueryContext;
import zone.ancap.mechamises.application.knowledge.service.WikiUnavailableException;
import zone.ancap.mechamises.domain.knowledge.WikiServer;
import zone.ancap.mechamises.domain.knowledge.WikiServer.Language;
import zone.ancap.mechamises.infrastructure.knowledge.adapter.out.*;

@Controller
public class WikiController {
    private final JdbiWikiServers servers;
    private final WikiCallLog journal;

    public WikiController(JdbiWikiServers servers, WikiCallLog journal) {
        this.servers = servers;
        this.journal = journal;
    }

    public record Summary(long version, WikiServer server, boolean keyConfigured) {}

    public record Overview(List<Summary> servers, List<WikiCallLog.Call> calls) {}

    public enum Action {
        SAVE,
        PING,
        TOOLS,
        SEARCH,
        PAGE
    }

    public record Form(
            long version,
            Language language,
            WikiServer.Protocol protocol,
            boolean enabled,
            String endpoint,
            int timeoutSeconds,
            int maxHits,
            int maxPassages,
            String ignoredHeadings,
            String apiKey,
            Action action,
            String argument) {
        WikiServer server() {
            if (language == null || action == null || endpoint == null) throw new IllegalArgumentException();
            var headings = Objects.requireNonNullElse(ignoredHeadings, "")
                    .lines()
                    .map(String::strip)
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toSet());
            return new WikiServer(
                    language,
                    Objects.requireNonNullElse(protocol, WikiServer.Protocol.MCP),
                    enabled,
                    URI.create(endpoint.strip()),
                    timeoutSeconds,
                    maxHits,
                    maxPassages,
                    headings);
        }

        String query() {
            if (argument == null || argument.isBlank()) throw new IllegalArgumentException();
            return argument.strip();
        }

        @Override
        public String toString() {
            return "Wiki configuration";
        }
    }

    @GetMapping("/api/v1/wikis")
    @ResponseBody
    Overview overview(@RequestParam(required = false) String mention) {
        var settings = Arrays.stream(WikiServer.Protocol.values())
                .flatMap(protocol -> Arrays.stream(Language.values()).map(lang -> servers.connection(lang, protocol)))
                .map(c -> new Summary(c.version(), c.server(), !c.key().isBlank()))
                .toList();
        return new Overview(settings, journal.recent(mention));
    }

    @GetMapping("/wikis")
    String page(Model model, @RequestParam(required = false) String mention) {
        model.addAttribute("overview", overview(mention));
        return "wikis";
    }

    @PostMapping("/wikis")
    String submit(@ModelAttribute Form form, Principal operator, Model model) {
        try {
            var result = execute(form, operator);
            if (form.action() == Action.SAVE) return "redirect:/wikis?saved";
            model.addAttribute("probe", result.toString());
        } catch (WikiHttpError failure) {
            model.addAttribute("wikiStatus", failure.status());
            model.addAttribute("wikiLanguage", form.language());
        } catch (IllegalArgumentException | ConcurrentModificationException | WikiUnavailableException e) {
            model.addAttribute("failed", true);
        }
        return page(model, null);
    }

    @PostMapping("/api/v1/wikis")
    @ResponseBody
    Object change(@RequestBody Form form, Principal operator) {
        try {
            return execute(form, operator);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        } catch (ConcurrentModificationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        } catch (WikiHttpError failure) {
            return org.springframework.http.ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("wikiStatus", failure.status()));
        } catch (WikiUnavailableException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY);
        }
    }

    private Object execute(Form form, Principal operator) {
        WikiServer server = form.server();
        if (form.action() == Action.SAVE) {
            servers.save(form.version(), server, form.apiKey(), operator.getName());
            return overview(null).servers();
        }
        var preview = servers.preview(server, form.apiKey());
        if (preview.version() != form.version()) throw new ConcurrentModificationException();
        var wiki = RecordedWiki.connect(preview, journal);
        return ScopedValue.where(QueryContext.TEST, true).call(() -> probe(wiki, form));
    }

    private static Object probe(RecordedWiki wiki, Form form) {
        return switch (form.action()) {
            case PING -> {
                wiki.checkAvailable();
                yield "OK";
            }
            case TOOLS -> wiki.tools();
            case SEARCH -> wiki.search(form.query(), form.maxHits());
            case PAGE -> wiki.page(form.query()).markdown();
            case SAVE -> throw new IllegalArgumentException();
        };
    }
}
