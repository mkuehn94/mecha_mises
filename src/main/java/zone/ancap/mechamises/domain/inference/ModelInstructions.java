package zone.ancap.mechamises.domain.inference;

import java.util.List;

public record ModelInstructions(
        long version, String classification, String searchTerms, List<String> blockedProviders) {
    public ModelInstructions {
        if (version < 0 || blockedProviders == null || blockedProviders.size() > 100)
            throw new IllegalArgumentException();
        classification = prompt(classification);
        searchTerms = prompt(searchTerms);
        blockedProviders = blockedProviders.stream()
                .map(ModelInstructions::provider)
                .distinct()
                .toList();
    }

    private static String prompt(String value) {
        if (value == null || value.isBlank() || value.length() > 32000) throw new IllegalArgumentException();
        return value.strip();
    }

    private static String provider(String value) {
        if (value == null
                || value.isBlank()
                || value.length() > 128
                || value.contains(",")
                || value.chars().anyMatch(Character::isISOControl)) throw new IllegalArgumentException();
        return value.strip();
    }
}
