package zone.ancap.mechamises.domain.answering;

import java.time.Duration;
import java.time.Instant;
import java.util.regex.Pattern;

public record ResponseWindow(Instant now, int hours) {
    private static final Pattern STOP =
            Pattern.compile("(?iu)^\\s*(?:@\\w+\\s+)*(?:stop|stopp|abmelden|unsubscribe|opt[ -]?out)[.!\\s]*$");

    public boolean expired(Instant posted) {
        return !now.isBefore(posted.plus(Duration.ofHours(hours)));
    }

    public static boolean optsOut(Mention mention) {
        return mention.addressesBot() && STOP.matcher(mention.text().value()).matches();
    }
}
