package zone.ancap.mechamises.answering.adapter;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * What X charges for reading, in US dollars. X does not report costs, so the bot works them out itself.
 *
 * @param mention one post that tags the bot
 * @param otherPost any other post, such as the parent of a mention
 */
@ConfigurationProperties("mecha-mises.x-prices")
record XPrices(BigDecimal mention, BigDecimal otherPost) {}
