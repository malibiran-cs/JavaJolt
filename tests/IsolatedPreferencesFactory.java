import java.util.HashMap;
import java.util.Map;
import java.util.prefs.AbstractPreferences;
import java.util.prefs.Preferences;
import java.util.prefs.PreferencesFactory;

/** Test-only memory store; Windows Preferences otherwise writes to the user registry. */
public final class IsolatedPreferencesFactory implements PreferencesFactory {
    private final Preferences user = new MemoryNode(null, "");
    private final Preferences system = new MemoryNode(null, "");

    public Preferences userRoot() { return user; }
    public Preferences systemRoot() { return system; }

    private static final class MemoryNode extends AbstractPreferences {
        private final Map<String, String> values = new HashMap<>();
        private final Map<String, MemoryNode> children = new HashMap<>();

        MemoryNode(MemoryNode parent, String name) { super(parent, name); }
        protected void putSpi(String key, String value) { values.put(key, value); }
        protected String getSpi(String key) { return values.get(key); }
        protected void removeSpi(String key) { values.remove(key); }
        protected String[] keysSpi() { return values.keySet().toArray(String[]::new); }
        protected String[] childrenNamesSpi() { return children.keySet().toArray(String[]::new); }
        protected AbstractPreferences childSpi(String name) {
            MemoryNode child = children.get(name);
            if (child == null || child.isRemoved()) {
                child = new MemoryNode(this, name);
                children.put(name, child);
            }
            return child;
        }
        protected void removeNodeSpi() { values.clear(); children.clear(); }
        protected void syncSpi() { }
        protected void flushSpi() { }
    }
}
