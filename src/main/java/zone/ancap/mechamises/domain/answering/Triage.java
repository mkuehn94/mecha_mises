package zone.ancap.mechamises.domain.answering;

/**
 * A first look at a mention, using simple rules that cost nothing.
 *
 * @param fewestWords a mention with fewer words than this is suspicious
 * @param mostCharacters a mention longer than this is suspicious
 */
public record Triage(int fewestWords, int mostCharacters) {

    public Assessment assess(Mention mention) {
        if (!mention.addressesBot()) {
            return new Assessment.Ignore(IgnoreReason.NOT_ADDRESSED);
        }
        int words = mention.text().wordCount();
        if (words == 0 && mention.parent().isEmpty()) {
            return new Assessment.Ignore(IgnoreReason.NOTHING_ASKED);
        }
        if (words < fewestWords || mention.text().length() > mostCharacters) {
            return new Assessment.Unsure();
        }
        return new Assessment.WorthAnswering();
    }
}
