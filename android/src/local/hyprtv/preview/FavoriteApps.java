package local.hyprtv.preview;

import android.content.SharedPreferences;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.List;
import local.hyprtv.preview.domain.FavoritesPolicy;

/** SharedPreferences adapter. An absent setting retains the original four defaults. */
final class FavoriteApps {
    private final SharedPreferences preferences;
    FavoriteApps(SharedPreferences preferences) { this.preferences = preferences; }
    private static List<String> ids(JSONArray apps) throws JSONException {
        List<String> result = new ArrayList<>();
        for (int i = 0; i < apps.length(); i++) result.add(apps.getJSONObject(i).getString("id"));
        return result;
    }
    JSONArray snapshot(JSONArray apps) throws JSONException {
        List<String> installed = ids(apps);
        if (!preferences.contains("favoriteApps")) return new JSONArray(installed.subList(0, Math.min(4, installed.size())));
        try {
            JSONArray stored = new JSONArray(preferences.getString("favoriteApps", "[]"));
            List<String> available = new ArrayList<>();
            for (int i = 0; i < stored.length() && available.size() < FavoritesPolicy.LIMIT; i++) {
                String id = stored.getString(i);
                if (installed.contains(id) && !available.contains(id)) available.add(id);
            }
            return new JSONArray(available);
        } catch (JSONException error) {
            Log.w("HyprTvPreview", "Invalid saved favorites; restoring default selection");
            return new JSONArray(installed.subList(0, Math.min(4, installed.size())));
        }
    }
    void save(JSONArray selected, JSONArray apps) throws JSONException {
        List<String> values = new ArrayList<>();
        for (int i = 0; i < selected.length(); i++) {
            if (!(selected.get(i) instanceof String)) throw new JSONException("Package string required");
            values.add(selected.getString(i));
        }
        List<String> validated = FavoritesPolicy.validate(values, ids(apps));
        preferences.edit().putString("favoriteApps", new JSONArray(validated).toString()).apply();
    }
}
