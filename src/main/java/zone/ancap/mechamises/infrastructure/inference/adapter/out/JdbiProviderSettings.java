package zone.ancap.mechamises.infrastructure.inference.adapter.out;

import java.net.URI;
import java.time.Duration;
import java.util.ConcurrentModificationException;
import org.jdbi.v3.core.Jdbi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.encrypt.Encryptors;
import org.springframework.stereotype.Component;
import zone.ancap.mechamises.application.inference.port.in.ProviderSettings;
import zone.ancap.mechamises.infrastructure.inference.config.InferenceProperties;

@Component
public final class JdbiProviderSettings implements ProviderSettings {
    private static final String SALT = "c57354a8e7c56648";
    private final Jdbi db;
    private final InferenceProperties defaults;
    private final String secret;
    private Connection active;

    private record Connection(long version, InferenceProperties properties, String cipher, boolean useDefault) {
        @Override
        public String toString() {
            return "Connection version " + version;
        }
    }

    public JdbiProviderSettings(
            Jdbi db, InferenceProperties defaults, @Value("${mecha-mises.x.token-encryption-key}") String secret) {
        this.db = db;
        this.defaults = defaults;
        this.secret = secret;
    }

    private Connection load() {
        return db.withHandle(h -> h.createQuery("SELECT * FROM inference_connection")
                .map((r, c) -> connection(
                        r.getLong("version"),
                        URI.create(r.getString("base_url")),
                        r.getInt("timeout_seconds"),
                        r.getString("encrypted_key"),
                        r.getBoolean("use_default")))
                .findOne()
                .orElseGet(() -> new Connection(0, defaults, null, true)));
    }

    private Connection connection(long version, URI url, int timeout, String cipher, boolean useDefault) {
        String key = useDefault && defaults.baseUrl().equals(url) ? defaults.apiKey() : "";
        if (cipher != null) key = Encryptors.delux(secret, SALT).decrypt(cipher);
        var properties = new InferenceProperties(url, key, Duration.ofSeconds(timeout), defaults.blockedProviders());
        return new Connection(version, properties, cipher, useDefault);
    }

    public synchronized InferenceProperties properties() {
        if (active == null) active = load();
        return active.properties();
    }

    @Override
    public synchronized View current() {
        var p = properties();
        return new View(
                active.version(),
                p.baseUrl().toString(),
                (int) p.timeout().toSeconds(),
                !p.apiKey().isBlank(),
                secret.length() >= 32);
    }

    @Override
    public synchronized View save(Change change, String actor) {
        if (current().version() != change.version()) throw new ConcurrentModificationException();
        URI url = endpoint(change);
        var next = updated(change, url);
        db.useTransaction(h -> {
            h.execute(
                    "INSERT INTO inference_change VALUES (?,?,?,?,?)",
                    next.version(),
                    url.toString(),
                    change.timeoutSeconds(),
                    actor,
                    System.currentTimeMillis());
            h.execute(
                    "INSERT OR REPLACE INTO inference_connection VALUES (1,?,?,?,?,?)",
                    next.version(),
                    url.toString(),
                    change.timeoutSeconds(),
                    next.cipher(),
                    next.useDefault());
        });
        active = next;
        return current();
    }

    private Connection updated(Change change, URI url) {
        String key = change.apiKey() == null ? "" : change.apiKey().strip();
        long revision = change.version() + 1;
        if (change.clearKey() && key.isEmpty()) return connection(revision, url, change.timeoutSeconds(), null, false);
        if (key.isEmpty()) {
            if (!url.equals(active.properties().baseUrl())) throw new IllegalArgumentException();
            return connection(revision, url, change.timeoutSeconds(), active.cipher(), active.useDefault());
        }
        if (change.clearKey() || secret.length() < 32 || !key.matches("[!-~]{1,4096}"))
            throw new IllegalArgumentException();
        return connection(
                revision,
                url,
                change.timeoutSeconds(),
                Encryptors.delux(secret, SALT).encrypt(key),
                false);
    }

    private static URI endpoint(Change change) {
        if (change.baseUrl() == null || change.timeoutSeconds() < 1 || change.timeoutSeconds() > 300)
            throw new IllegalArgumentException();
        var url = URI.create(change.baseUrl().strip().replaceFirst("/+$", ""));
        if (!"https".equals(url.getScheme())
                || url.getHost() == null
                || url.getUserInfo() != null
                || url.getQuery() != null
                || url.getFragment() != null
                || url.getPort() > 65535) throw new IllegalArgumentException();
        return url;
    }
}
