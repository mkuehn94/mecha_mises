package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import com.x.xdk.models.Schemas;
import java.util.List;
import java.util.Optional;

/** Reads what X says about how posts relate to each other. */
public final class XPosts {

    private static final String REPLIED_TO = "replied_to";

    private XPosts() {}

    /** Returns the id of the post that this one replies to, if it is a reply. */
    static Optional<String> parentIdOf(Schemas.Post post) {
        List<Schemas.PostReferencedPostsItem> references =
                post.getReferencedPosts() == null ? List.of() : post.getReferencedPosts();
        return references.stream()
                .filter(reference -> REPLIED_TO.equals(reference.getType()))
                .map(Schemas.PostReferencedPostsItem::getId)
                .findFirst();
    }

    static boolean isReplyTo(Schemas.Post post, String id) {
        return parentIdOf(post).filter(id::equals).isPresent();
    }
}
