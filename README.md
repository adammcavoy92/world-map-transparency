# World Map Transparency 1.0.0

See the game behind your map while walking or running. Hold Shift to use the moving opacity while standing still. With click-through enabled, hold the configured modifier to use left and right clicks on the game behind the map. Release it to interact with the map again.

## Settings

| Setting | Default |
|---|---|
| Moving opacity | 65% |
| Stationary opacity | 100% |
| Enable click-through | On |
| Hold for click-through | Shift |

Shift always uses moving opacity. You can change the click-through key to Control or Alt independently. Game modifiers still apply.

## Compatibility

Tested on Windows with the built-in OSRS world map and Reimagined World Map’s in-game view. The separate pop-out is unsupported.

Reimagined support depends on its Swing window layout and desktop window shaping. While click-through is active the plugin paints the map surface in RuneLite and temporarily reduces the original window's visible region. Map controls may disappear until release. Middle drag and wheel events over that surface are passed to the map component. No clicks are generated for the game.

## Development

Use JDK 21 and Gradle 8.14.3. Run `gradle clean build run` to start the development client. The motion check covers opacity transitions. Check input and restoration manually in a safe area before using the feature in combat.
