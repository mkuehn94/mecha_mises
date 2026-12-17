package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import java.io.Console;
import java.nio.CharBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.jdbi.v3.core.Jdbi;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;
import zone.ancap.mechamises.infrastructure.admin.adapter.out.JdbiAccounts;
import zone.ancap.mechamises.infrastructure.admin.adapter.out.JdbiApiKeys;

/** Interactive bootstrap against an existing installation. No web context or background jobs. */
public record FirstApiKey(Jdbi db, Clock clock) {
    public static void run(String[] args) {
        Console terminal = System.console();
        if (terminal == null || !terminal.isTerminal())
            throw new IllegalStateException("Interactive terminal required");
        if (args.length != 2 || !Files.isRegularFile(Path.of(args[1])))
            throw new IllegalArgumentException("Expected an existing database file");
        var db = Jdbi.create("jdbc:sqlite:" + Path.of(args[1]).toUri().toASCIIString() + "?mode=rw");
        var cli = new FirstApiKey(db, Clock.systemUTC());
        String user = terminal.readLine("Admin username: ");
        String rights =
                terminal.readLine("Permissions %s comma-separated [READ]: ", Arrays.toString(Permission.values()));
        var scopes = Arrays.stream((rights.isBlank() ? "READ" : rights).split(","))
                .map(String::strip)
                .map(Permission::valueOf)
                .collect(Collectors.toSet());
        int days = Integer.parseInt(terminal.readLine("Lifetime in days (1–365): "));
        char[] password = terminal.readPassword("Admin password: ");
        if (password == null) return;
        try {
            var issued = cli.issue(user, CharBuffer.wrap(password), scopes, days);
            terminal.printf("Copy once, expires %s%n%s%n", issued.key().expiresAt(), issued.secret());
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    ManageKeys.Issued issue(String user, CharSequence password, Set<Permission> rights, int days) {
        if (days < 1 || days > 365) throw new IllegalArgumentException("Invalid lifetime");
        var passwords = PasswordEncoderFactories.createDelegatingPasswordEncoder();
        var keys = new ManageKeys(new JdbiApiKeys(db), clock);
        return db.inTransaction(h -> {
            if (!keys.list().isEmpty()) throw new IllegalStateException("An API key has already been issued");
            var account = new JdbiAccounts(db).find(user);
            if (account.isEmpty() || !passwords.matches(password, account.get().passwordHash()))
                throw new IllegalArgumentException("Invalid admin credentials");
            return keys.create(
                    ManageKeys.Actor.operator(user),
                    "Local bootstrap",
                    rights,
                    clock.instant().plus(Duration.ofDays(days)));
        });
    }
}
