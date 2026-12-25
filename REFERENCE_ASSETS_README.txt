Five Elemental Stones - reference textures and effects update

The five item textures are cropped from the five user-provided reference images and downsampled with nearest-neighbor scaling for Minecraft pixel-art rendering. Stone IDs remain red, yellow, green, blue, black (gray appearance). Cyan uses aqua name color.

Included behavior in source:
- Inventory effects are applied while a stone is anywhere in the player's inventory.
- Dropped stone item entities receive a glowing outline colored to match the stone.
- The player's scoreboard name color follows the first owned stone in the configured order (red, yellow, green, blue, gray); owning all five changes it to light purple.
- The colored name team is removed when the player no longer carries any stones.

This is source code, not a built JAR. A Gradle build and in-game test are still required before installation. Player scoreboard team colors are used for the colored name and glowing outline; this can replace an existing scoreboard team assignment while the effect is active.
