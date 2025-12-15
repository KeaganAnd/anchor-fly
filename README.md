# AnchorFly

A Paper/Spigot Minecraft plugin that grants creative-style flight within a horizontal radius around a player-owned beacon called a **Flight Anchor**.

## Features

### Flight Anchor System
- **Custom Beacon Item**: Special beacon with persistent data tracking
- **One Anchor Per Player**: Each player can only own one anchor at a time
- **Horizontal Flight Zone**: Flight enabled within a configurable radius (calculated on X/Z axis only)
- **Unlimited Vertical Movement**: No height restrictions while within range
- **Automatic Flight Control**: Flight automatically enables/disables as players move in/out of range

### Radius System
- **Default Radius**: 10 blocks (configurable)
- **Maximum Radius**: 150 blocks
- **Upgrade Mechanic**: Shift + Right Click the beacon with a Netherite Block
- **Upgrade Amount**: +10 blocks per Netherite Block
- **Persistent Storage**: Radius is saved in the item and config
- **Visual Feedback**: Live hologram updates when radius changes

### Smart Warnings
- **Edge Warning**: Alert when reaching 80% of flight radius (only while flying)
- **Flight Messages**: "Flight enabled" and "Flight disabled" notifications
- **Clear Feedback**: Messages only appear when actively flying

### Hologram Display
Each anchor shows a 4-line floating hologram:
- Player's name + "Flight Anchor"
- Current radius in blocks
- Upgrade instructions (line 1)
- Upgrade instructions (line 2)

### Anchor Protection
- **Owner-Only Interaction**: Only the anchor owner can interact with or break their anchor
- **No Default GUI**: Beacon interface is completely disabled
- **Radius Preservation**: Breaking the anchor returns it with the current radius intact
- **No Beacon Drop**: Prevents duplication exploits

### Placement Cooldown
- **1 Hour Cooldown**: Players must wait 1 hour between anchor placements
- **Time Display**: Shows remaining cooldown time in minutes and seconds
- **Admin Override**: Command to reset cooldowns

### Crafting Recipe
The Flight Anchor can be crafted in a 3x3 crafting table:

```
[Feather]       [Elytra]         [Feather]
[Conduit]       [Beacon]         [Dragon's Breath]
[Echo Shard]    [Nether Star]    [Phantom Membrane]
```

**Required Materials:**
- 1x Beacon (center)
- 1x Elytra (top center)
- 1x Conduit (left middle)
- 1x Dragon's Breath (right middle)
- 1x Echo Shard (bottom left)
- 1x Nether Star (bottom center)
- 1x Phantom Membrane (bottom right)
- 2x Feather (top corners)

### Data Persistence
- Anchor locations saved in `config.yml`
- Radius values saved per player
- Holograms automatically restored on server startup
- Safe cleanup on plugin disable

## Installation

1. Download the latest `AnchorFly.jar`
2. Place it in your server's `plugins` folder
3. Restart or reload your server
4. Plugin will generate a default `config.yml`

## Requirements

- Paper 1.20.4+ or Spigot 1.20.4+
- Java 17+
- No external dependencies

## Commands

| Command | Description | Permission |
|---------|-------------|------------|
| `/giveanchor` | Gives you a Flight Anchor item | `anchorfly.use` |
| `/resetcooldown` | Reset your anchor placement cooldown | `anchorfly.use` |
| `/resetcooldown <player>` | Reset another player's cooldown | `anchorfly.admin` |

## Permissions

| Permission | Default | Description |
|------------|---------|-------------|
| `anchorfly.use` | `true` | Basic plugin usage |
| `anchorfly.admin` | `op` | Admin commands (reset others' cooldowns) |

## Usage Guide

### Getting Started

1. **Obtain a Flight Anchor**
   - Craft using the recipe above, or
   - Use `/giveanchor` command

2. **Place Your Anchor**
   - Right-click to place the beacon
   - Hologram appears showing your name and radius
   - You can only place one anchor at a time
   - 1-hour cooldown applies between placements

3. **Enable Flight**
   - Walk within the anchor's radius
   - Flight automatically enables
   - Press space twice to start flying
   - Stay within the horizontal range (unlimited vertical movement)

### Upgrading Your Anchor

1. Obtain **Netherite Blocks**
2. **Shift + Right Click** your placed beacon while holding a Netherite Block
3. Radius increases by **+10 blocks** per block
4. Maximum radius: **150 blocks**
5. Hologram updates instantly

### Moving Your Anchor

1. Break your existing anchor (owner-only)
2. Anchor returns to inventory **with saved radius**
3. Item lore displays current radius
4. Wait for cooldown to expire (1 hour)
5. Place at new location with preserved radius

### Item Lore

The Flight Anchor item shows:
- "Place to enable flight"
- "Radius: X blocks"
- "Only one can be placed at a time"

### Cooldown Management

- **Check Time**: Attempt to place; error message shows time remaining
- **Reset Your Own**: `/resetcooldown`
- **Admin Reset Others**: `/resetcooldown <playername>`

## Configuration

The plugin automatically saves data to `config.yml`:

```yaml
anchors:
  <player-uuid>:
    world: world
    x: 100.0
    y: 64.0
    z: 200.0
    radius: 50.0
```

## Technical Details

- **Flight Detection**: Scheduled task runs every 10 ticks (0.5 seconds)
- **Distance Calculation**: Horizontal only (X/Z axis) using Pythagorean theorem
- **Hologram Implementation**: Multiple invisible armor stands with custom names
- **Item Identification**: PersistentDataContainer with custom keys
- **Radius Storage**: Both in item metadata and config file

## Troubleshooting

**Flight not working?**
- Ensure you're within the horizontal radius
- Check if the anchor is in the same world
- Verify the hologram is visible (indicates anchor is loaded)

**Can't place anchor?**
- Already have one placed? Break it first
- Check cooldown with placement attempt
- Use `/resetcooldown` if needed

**Hologram not showing?**
- Server restart required if chunks weren't loaded
- Holograms reload automatically on startup

**Radius not saving?**
- Check config.yml for entry
- Verify item lore shows correct radius
- Contact admin if persistence fails

## Support

For issues, suggestions, or contributions, please open an issue on the project repository.

## License

This plugin is provided as-is for use on Minecraft servers.

---

**Version**: 1.0  
**API**: Paper/Spigot 1.20+  
**Java**: 17+
