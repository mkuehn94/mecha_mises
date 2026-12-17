package zone.ancap.mechamises.xaccount.application;

/** Something needs the bot's account on X, but no account is connected. */
public class NotConnectedException extends RuntimeException {

    public NotConnectedException() {
        super("No X account is connected");
    }
}
