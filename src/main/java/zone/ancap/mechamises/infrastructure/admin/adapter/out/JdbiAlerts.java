package zone.ancap.mechamises.infrastructure.admin.adapter.out;

import java.util.*;
import java.util.stream.Collectors;
import org.jdbi.v3.core.Handle;
import org.jdbi.v3.core.Jdbi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.encrypt.Encryptors;
import org.springframework.stereotype.Component;
import zone.ancap.mechamises.application.admin.port.in.Alerts;
import zone.ancap.mechamises.domain.admin.AlertRules;
import zone.ancap.mechamises.domain.admin.AlertRules.Route;

@Component
public class JdbiAlerts implements Alerts {
    private final Jdbi db;
    private final String key;
    private static final String SALT = "af08e7a3df191fca";

    public JdbiAlerts(Jdbi db, @Value("${mecha-mises.x.token-encryption-key}") String key) {
        this.db = db;
        this.key = key;
    }

    @Override
    public Settings current() {
        return db.withHandle(h -> h.createQuery("SELECT * FROM alert_settings")
                .map((r, c) -> new Settings(
                        r.getLong("revision"),
                        r.getString("chat"),
                        r.getString("encrypted_token") != null,
                        new AlertRules(
                                r.getInt("warning"),
                                r.getInt("backlog"),
                                r.getInt("stale_minutes"),
                                Arrays.stream(r.getString("routes").split(","))
                                        .filter(s -> !s.isBlank())
                                        .map(Route::valueOf)
                                        .collect(Collectors.toSet()))))
                .one());
    }

    @Override
    public void change(long revision, String chat, String token, AlertRules rules, String actor) {
        if (!chat.matches("-?[0-9]{1,20}|")) throw new IllegalArgumentException();
        String encrypted = encrypt(token);
        if (!rules.routes().isEmpty()
                && (chat.isBlank() || encrypted == null && !current().configured()))
            throw new IllegalArgumentException();
        int updated = db.withHandle(h -> h.createUpdate("""
            UPDATE alert_settings SET revision=revision+1,chat=:chat,
             encrypted_token=coalesce(:secret,encrypted_token),warning=:warn,backlog=:backlog,
             stale_minutes=:stale,routes=:routes,changed_by=:actor WHERE revision=:revision
            """)
                .bind("chat", chat)
                .bind("secret", encrypted)
                .bind("warn", rules.warning())
                .bind("backlog", rules.backlog())
                .bind("stale", rules.staleMinutes())
                .bind("actor", actor)
                .bind("revision", revision)
                .bind(
                        "routes",
                        rules.routes().stream().map(Route::name).sorted().collect(Collectors.joining(",")))
                .execute());
        if (updated == 0) throw new ConcurrentModificationException();
    }

    private String encrypt(String token) {
        if (token == null || token.isBlank()) return null;
        if (key.length() < 32 || !token.matches("[0-9]{1,20}:[A-Za-z0-9_-]{8,128}"))
            throw new IllegalArgumentException();
        return Encryptors.delux(key, SALT).encrypt(token);
    }

    String secret(long revision) {
        String token = db.withHandle(h -> h.createQuery(
                        "SELECT encrypted_token FROM alert_settings WHERE encrypted_token IS NOT NULL AND revision=:rev")
                .bind("rev", revision)
                .mapTo(String.class)
                .findOne()
                .orElseThrow());
        return Encryptors.delux(key, SALT).decrypt(token);
    }

    @Override
    public List<Incident> active() {
        return db.withHandle(h -> read(h, false));
    }

    @Override
    public List<Incident> history() {
        return db.withHandle(h -> read(h, true));
    }

    private List<Incident> read(Handle h, boolean closed) {
        return h.createQuery("""
            SELECT * FROM incident WHERE account=(SELECT account_id FROM current_bot)
            AND (closed IS NOT NULL)=:closed ORDER BY opened DESC,id DESC LIMIT 100
            """)
                .bind("closed", closed)
                .map((r, c) -> new Incident(
                        r.getLong("id"),
                        r.getString("code"),
                        r.getString("detail"),
                        r.getLong("opened"),
                        r.getObject("acknowledged") == null ? null : r.getLong("acknowledged"),
                        r.getObject("closed") == null ? null : r.getLong("closed"),
                        r.getObject("delivered") == null ? null : r.getLong("delivered")))
                .list();
    }

    @Override
    public void acknowledge(long id) {
        db.useHandle(h -> h.createUpdate("""
           UPDATE incident SET acknowledged=coalesce(acknowledged,:now)
           WHERE id=:id AND account=(SELECT account_id FROM current_bot) AND closed IS NULL
           """)
                .bind("id", id)
                .bind("now", System.currentTimeMillis())
                .execute());
    }

    @Override
    public void delivered(long id) {
        db.useHandle(h -> h.createUpdate("UPDATE incident SET delivered=:now WHERE id=:id")
                .bind("id", id)
                .bind("now", System.currentTimeMillis())
                .execute());
    }

    @Override
    public void reconcile(Map<String, String> observed) {
        long now = System.currentTimeMillis();
        db.useTransaction(h -> {
            for (Incident active : read(h, false)) {
                if (!observed.containsKey(active.code()))
                    h.execute("UPDATE incident SET closed=? WHERE id=?", now, active.id());
            }
            observed.forEach((code, detail) -> h.execute("""
                INSERT INTO incident(account,code,detail,opened)
                VALUES ((SELECT account_id FROM current_bot),?,?,?)
                ON CONFLICT(account,code) WHERE closed IS NULL DO UPDATE SET detail=excluded.detail
                WHERE detail<>excluded.detail
                """, code, detail, now));
        });
    }

    @Override
    public Set<String> outages() {
        return db.withHandle(h -> h.createQuery("""
            SELECT 'wiki'||language FROM wiki_call
              WHERE id IN (SELECT max(id) FROM wiki_call WHERE test=0 AND status<>'RUNNING'
              AND x_account_id=(SELECT account_id FROM current_bot) GROUP BY language)
              AND status IN ('ERROR','INDEXING')
            UNION SELECT 'model' FROM active_processing_step WHERE id=(
                SELECT max(id) FROM active_processing_step
                WHERE name IN ('reply','search_terms') AND status IN ('done','failed')
            ) AND status='failed'
            """).mapTo(String.class).collect(Collectors.toSet()));
    }
}
