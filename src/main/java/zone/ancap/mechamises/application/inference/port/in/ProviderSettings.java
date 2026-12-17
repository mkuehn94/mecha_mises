package zone.ancap.mechamises.application.inference.port.in;

public interface ProviderSettings {
    record View(long version, String baseUrl, int timeoutSeconds, boolean configured, boolean canStoreKey) {}

    record Change(long version, String baseUrl, int timeoutSeconds, String apiKey, boolean clearKey) {
        @Override
        public String toString() {
            return "Provider settings version " + version;
        }
    }

    View current();

    View save(Change change, String actor);
}
