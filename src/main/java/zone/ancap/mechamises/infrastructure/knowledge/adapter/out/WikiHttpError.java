package zone.ancap.mechamises.infrastructure.knowledge.adapter.out;

import zone.ancap.mechamises.application.knowledge.service.WikiUnavailableException;

/** Only the status code is safe to display. The response body may include private data. */
public final class WikiHttpError extends WikiUnavailableException {
    private final int status;

    WikiHttpError(int status) {
        super("HTTP " + status);
        this.status = status;
    }

    public int status() {
        return status;
    }

    @Override
    public boolean temporary() {
        return status == 408 || status == 429 || status >= 500;
    }
}
