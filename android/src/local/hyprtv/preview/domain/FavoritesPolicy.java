package local.hyprtv.preview.domain;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Validates an ordered quick-access selection against the current safe installed-app catalog. */
public final class FavoritesPolicy {
    public static final int LIMIT = 16;
    private FavoritesPolicy() { }
    public static List<String> validate(List<String> selected, List<String> installed) {
        if (selected.size() > LIMIT || new HashSet<>(selected).size() != selected.size() || !installed.containsAll(selected))
            throw new IllegalArgumentException("Invalid favorites selection");
        return new ArrayList<>(selected);
    }
}
