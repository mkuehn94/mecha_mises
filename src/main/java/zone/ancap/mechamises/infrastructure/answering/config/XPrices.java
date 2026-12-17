package zone.ancap.mechamises.infrastructure.answering.config;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * What X charges, in US dollars. X does not report costs, so the bot works them out itself.
 *
 * @param ownRead reading a post that belongs to the bot's account: one that tags it, or one it wrote
 * @param otherPost reading any other post, such as the parent of a mention
 * @param reply posting a reply without a link to somebody who tagged the bot
 */
@ConfigurationProperties("mecha-mises.x-prices")
public record XPrices(BigDecimal ownRead, BigDecimal otherPost, BigDecimal reply) {}
