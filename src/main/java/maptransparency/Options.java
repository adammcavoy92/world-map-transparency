package maptransparency;
import net.runelite.client.config.*;

@ConfigGroup("worldMapTransparency")
public interface Options extends Config {
    enum Modifier { SHIFT, CONTROL, ALT }

    @Range(min=10,max=100) @Units("%")
    @ConfigItem(keyName="moving",name="Moving opacity",description="While walking or running",position=0)
    default int moving() { return 65; }

    @Range(min=10,max=100) @Units("%")
    @ConfigItem(keyName="still",name="Stationary opacity",description="While standing still",position=1)
    default int still() { return 100; }

    @ConfigItem(keyName="enabled",name="Enable click-through",description="Hold a modifier to interact with the game beneath the map",position=2)
    default boolean enabled() { return true; }

    @ConfigItem(keyName="modifier",name="Hold for click-through",description="The game also receives this modifier",position=3)
    default Modifier modifier() { return Modifier.SHIFT; }
}
