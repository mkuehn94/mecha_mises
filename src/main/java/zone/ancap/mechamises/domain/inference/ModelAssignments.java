package zone.ancap.mechamises.domain.inference;

import java.util.List;

/** Model IDs are provider-defined. An unavailable ID can remain assigned until the operator changes it. */
public record ModelAssignments(String classification, String searchTerms, String reply, String review) {
    public void validateChangesFrom(ModelAssignments old, List<String> available) {
        requireKnown(classification, old.classification, available);
        requireKnown(searchTerms, old.searchTerms, available);
        requireKnown(reply, old.reply, available);
        requireKnown(review, old.review, available);
    }

    private static void requireKnown(String id, String previous, List<String> available) {
        if (id == null || id.isBlank() || (!id.equals(previous) && !available.contains(id)))
            throw new IllegalArgumentException("Unknown model");
    }
}
