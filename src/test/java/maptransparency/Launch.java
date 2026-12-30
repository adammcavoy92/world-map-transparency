package maptransparency;
import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;
public final class Launch {
    public static void main(String[] args) throws Exception {
        ExternalPluginManager.loadBuiltin(TransparencyPlugin.class);
        RuneLite.main(args);
    }
}
