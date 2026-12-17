package zone.ancap.mechamises.application.answering.service;

import java.time.Duration;

/** How long to wait before the next round: the usual interval, and longer after each failure in a row. */
public class PollingPace {

    private final Duration interval;
    private final Duration longestPause;
    private Duration pause;

    public PollingPace(Duration interval, Duration longestPause) {
        this.interval = interval;
        this.longestPause = longestPause;
        this.pause = interval;
    }

    public Duration pause() {
        return pause;
    }

    public void succeeded() {
        pause = interval;
    }

    public void failed() {
        Duration doubled = pause.multipliedBy(2);
        pause = doubled.compareTo(longestPause) < 0 ? doubled : longestPause;
    }
}
