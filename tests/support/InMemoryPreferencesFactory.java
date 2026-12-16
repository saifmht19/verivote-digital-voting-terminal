package verivote.test;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.prefs.AbstractPreferences;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import java.util.prefs.PreferencesFactory;

/** Keeps headless Logisim verification independent of the Windows registry. */
public final class InMemoryPreferencesFactory implements PreferencesFactory {
  private static final Preferences ROOT = new MemoryPreferences(null, "");

  @Override public Preferences userRoot() { return ROOT; }
  @Override public Preferences systemRoot() { return ROOT; }

  private static final class MemoryPreferences extends AbstractPreferences {
    private final Map<String, String> values = new ConcurrentHashMap<>();
    private final Map<String, MemoryPreferences> children = new ConcurrentHashMap<>();

    MemoryPreferences(AbstractPreferences parent, String name) { super(parent, name); }

    @Override protected void putSpi(String key, String value) { values.put(key, value); }
    @Override protected String getSpi(String key) { return values.get(key); }
    @Override protected void removeSpi(String key) { values.remove(key); }
    @Override protected void removeNodeSpi() { values.clear(); children.clear(); }
    @Override protected String[] keysSpi() { return values.keySet().toArray(String[]::new); }
    @Override protected String[] childrenNamesSpi() { return children.keySet().toArray(String[]::new); }
    @Override protected AbstractPreferences childSpi(String name) {
      return children.computeIfAbsent(name, key -> new MemoryPreferences(this, key));
    }
    @Override protected void syncSpi() throws BackingStoreException {}
    @Override protected void flushSpi() throws BackingStoreException {}
  }
}
