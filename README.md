# Multi Cursor (Minecraft 1.20.1 / Fabric)

## Build (Windows PowerShell, JDK 17 or 21)
    .\gradlew.bat build
Place `build\libs\multicursor-1.0.0.jar` in the mods folder. Requires the Fabric API.

## Controls

- Alt + drag left: Select the items you drag over

- Drop on an empty slot: Place items into empty slots in that inventory, starting from the selected slot

- Drop on a Shulker Box: Store items (any items that don’t fit will remain in their original positions)

- Right-click / Esc / drop outside a slot: Cancel

## Specifications

- Slots intended solely for retrieving items (such as crafting results or furnace output) are excluded

- This feature is disabled in the Creative inventory screen

- Items can only be stored in vanilla Shulker Boxes (Ender Chests are not supported)
