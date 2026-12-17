package zone.ancap.architecture.fixture.frameworkindomain.domain.ordering;

import java.time.Clock;
import org.springframework.beans.factory.annotation.Autowired;

/** The mistake: a domain class that relies on the framework. */
public class Order {

    @Autowired
    private Clock clock;
}
