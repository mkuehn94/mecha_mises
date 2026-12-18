package zone.ancap.mechamises.infrastructure.knowledge.adapter.out;

import zone.ancap.mechamises.application.knowledge.service.WikiUnavailableException;

final class IndexBuilding extends WikiUnavailableException {
    IndexBuilding() {
        super("The wiki is still building its search index");
    }
}
