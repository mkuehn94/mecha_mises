package zone.ancap.mechamises.application.admin.port.out;

public interface AlertDelivery {
    boolean send(long settingsVersion, String text);
}
