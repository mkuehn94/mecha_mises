package zone.ancap.mechamises.application.answering.port.out;

/** Downloads the next bounded batch into the durable inbox. */
public interface MentionSource {
    boolean isConnected();

    void fetch();
}
