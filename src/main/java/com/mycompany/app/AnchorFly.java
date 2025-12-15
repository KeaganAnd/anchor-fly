package com.example.anchorfly;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public class AnchorFly extends JavaPlugin implements Listener {

    private final Map<UUID, Location> anchors = new HashMap<>();
    private final Map<UUID, Double> radii = new HashMap<>();
    private final Map<UUID, List<ArmorStand>> holograms = new HashMap<>();
    private final Map<UUID, Long> placementCooldowns = new HashMap<>();

    private final Set<UUID> flying = new HashSet<>();
    private final Set<UUID> warnedEdge = new HashSet<>();

    private NamespacedKey anchorKey;
    private NamespacedKey radiusKey;

    private static final double DEFAULT_RADIUS = 10.0;
    private static final double MAX_RADIUS = 150.0;
    private static final long COOLDOWN_TIME = 60 * 60 * 1000; // 1 hour in milliseconds

    @Override
    public void onEnable() {
        anchorKey = new NamespacedKey(this, "flight_anchor");
        radiusKey = new NamespacedKey(this, "anchor_radius");
        getServer().getPluginManager().registerEvents(this, this);
        registerCraftingRecipe();
        loadAnchors();

        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                updateFlight(p);
            }
        }, 0L, 10L);
    }

    @Override
    public void onDisable() {
        saveAnchors();
        holograms.values().forEach(holoList -> {
            if (holoList != null) {
                holoList.forEach(h -> {
                    if (h != null && !h.isDead()) h.remove();
                });
            }
        });
    }

    /* -------------------- UTIL -------------------- */

    private String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s);
    }

    private void registerCraftingRecipe() {
        ItemStack result = createAnchorItem(DEFAULT_RADIUS);
        NamespacedKey recipeKey = new NamespacedKey(this, "flight_anchor_recipe");
        ShapedRecipe recipe = new ShapedRecipe(recipeKey, result);
        
        // Pattern:
        //  F W F    F = Feather, W = Elytra
        //  C B D    C = Conduit, B = Beacon, D = Dragon's Breath
        //  E N P    E = Echo Shard, N = Nether Star, P = Phantom Membrane
        recipe.shape("FWF", "CBD", "ENP");
        recipe.setIngredient('F', Material.FEATHER);
        recipe.setIngredient('W', Material.ELYTRA);
        recipe.setIngredient('C', Material.CONDUIT);
        recipe.setIngredient('B', Material.BEACON);
        recipe.setIngredient('D', Material.DRAGON_BREATH);
        recipe.setIngredient('E', Material.ECHO_SHARD);
        recipe.setIngredient('N', Material.NETHER_STAR);
        recipe.setIngredient('P', Material.PHANTOM_MEMBRANE);
        
        Bukkit.addRecipe(recipe);
    }

    /* -------------------- ITEM -------------------- */

    private ItemStack createAnchorItem(double radius) {
        ItemStack item = new ItemStack(Material.BEACON);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(color("&bFlight Anchor"));
        meta.setLore(List.of(
            color("&7Place to enable flight"),
            color("&7Radius: &e" + (int) radius + " blocks"),
            color("&8Only one can be placed at a time")
        ));
        meta.getPersistentDataContainer().set(anchorKey, PersistentDataType.BYTE, (byte) 1);
        meta.getPersistentDataContainer().set(radiusKey, PersistentDataType.DOUBLE, radius);

        item.setItemMeta(meta);
        return item;
    }

    private boolean isAnchorItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer()
                .has(anchorKey, PersistentDataType.BYTE);
    }

    /* -------------------- COMMAND -------------------- */

    @Override
    public boolean onCommand(org.bukkit.command.CommandSender sender,
                             org.bukkit.command.Command cmd,
                             String label,
                             String[] args) {

        if (!(sender instanceof Player player)) return true;

        if (cmd.getName().equalsIgnoreCase("giveanchor")) {
            if (anchors.containsKey(player.getUniqueId())) {
                player.sendMessage(color("&cYou already have an anchor placed."));
                return true;
            }
            player.getInventory().addItem(createAnchorItem(DEFAULT_RADIUS));
            player.sendMessage(color("&aFlight Anchor given."));
        }
        
        if (cmd.getName().equalsIgnoreCase("resetcooldown")) {
            UUID targetId;
            if (args.length > 0 && player.hasPermission("anchorfly.admin")) {
                Player target = Bukkit.getPlayer(args[0]);
                if (target == null) {
                    player.sendMessage(color("&cPlayer not found."));
                    return true;
                }
                targetId = target.getUniqueId();
            } else {
                targetId = player.getUniqueId();
            }
            
            if (placementCooldowns.containsKey(targetId)) {
                placementCooldowns.remove(targetId);
                if (targetId.equals(player.getUniqueId())) {
                    player.sendMessage(color("&aYour placement cooldown has been reset."));
                } else {
                    player.sendMessage(color("&aCooldown reset for " + Bukkit.getPlayer(targetId).getName() + "."));
                }
            } else {
                player.sendMessage(color("&cNo active cooldown found."));
            }
        }
        
        return true;
    }

    /* -------------------- PLACE -------------------- */

    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        if (!isAnchorItem(e.getItemInHand())) return;

        Player player = e.getPlayer();
        UUID id = player.getUniqueId();

        if (anchors.containsKey(id)) {
            e.setCancelled(true);
            player.sendMessage(color("&cYou already placed an anchor."));
            return;
        }
        
        // Check cooldown
        if (placementCooldowns.containsKey(id)) {
            long timeLeft = (placementCooldowns.get(id) + COOLDOWN_TIME) - System.currentTimeMillis();
            if (timeLeft > 0) {
                e.setCancelled(true);
                long minutesLeft = timeLeft / (60 * 1000);
                long secondsLeft = (timeLeft % (60 * 1000)) / 1000;
                player.sendMessage(color("&cYou must wait &e" + minutesLeft + "m " + secondsLeft + "s &cbefore placing another anchor."));
                return;
            }
        }

        // Read the saved radius from the item
        double savedRadius = DEFAULT_RADIUS;
        ItemMeta meta = e.getItemInHand().getItemMeta();
        if (meta != null && meta.getPersistentDataContainer().has(radiusKey, PersistentDataType.DOUBLE)) {
            savedRadius = meta.getPersistentDataContainer().get(radiusKey, PersistentDataType.DOUBLE);
        }

        Location loc = e.getBlockPlaced().getLocation();
        anchors.put(id, loc);
        radii.put(id, savedRadius);
        placementCooldowns.put(id, System.currentTimeMillis());

        List<ArmorStand> holo = spawnHologram(loc, savedRadius, player.getName());
        holograms.put(id, holo);

        saveAnchors();
        player.sendMessage(color("&aAnchor placed. Radius: &e" + (int) savedRadius + "&a blocks."));
    }

    /* -------------------- BREAK -------------------- */

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        UUID owner = findOwner(e.getBlock().getLocation());
        if (owner == null) return;

        Player player = e.getPlayer();

        if (!player.getUniqueId().equals(owner)) {
            e.setCancelled(true);
            player.sendMessage(color("&cYou cannot break another player's flight anchor."));
            return;
        }

        e.setDropItems(false);
        e.setExpToDrop(0);

        // Save the current radius
        double currentRadius = radii.get(owner);

        anchors.remove(owner);
        radii.remove(owner);

        List<ArmorStand> holoList = holograms.remove(owner);
        if (holoList != null) {
            holoList.forEach(h -> {
                if (h != null && !h.isDead()) h.remove();
            });
        }

        saveAnchors();

        // Return anchor with saved radius
        player.getInventory().addItem(createAnchorItem(currentRadius));
        player.sendMessage(color("&aFlight Anchor returned with &e" + (int) currentRadius + "&a blocks radius."));

        flying.remove(owner);
        warnedEdge.remove(owner);
    }

    /* -------------------- INTERACT -------------------- */

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Block b = e.getClickedBlock();
        if (b == null || b.getType() != Material.BEACON) return;

        UUID owner = findOwner(b.getLocation());
        if (owner == null) return;

        e.setCancelled(true);

        Player player = e.getPlayer();
        if (!player.getUniqueId().equals(owner)) return;
        if (!player.isSneaking()) return;

        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType() != Material.NETHERITE_BLOCK) return;

        double current = radii.get(owner);
        if (current >= MAX_RADIUS) {
            player.sendMessage(color("&cAnchor is already at max distance."));
            return;
        }

        double newRadius = Math.min(MAX_RADIUS, current + 10);
        radii.put(owner, newRadius);
        saveAnchors();

        updateHologram(owner, newRadius);
        hand.setAmount(hand.getAmount() - 1);

        player.sendMessage(color("&aRadius increased to &e" + (int) newRadius + "&a blocks."));
    }

    /* -------------------- FLIGHT -------------------- */

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        updateFlight(e.getPlayer());
    }

    private void updateFlight(Player p) {
        UUID id = p.getUniqueId();
        if (!anchors.containsKey(id)) {
            disableFlight(p);
            return;
        }

        Location a = anchors.get(id);
        double r = radii.get(id);

        double dx = p.getX() - a.getX();
        double dz = p.getZ() - a.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);

        if (dist <= r) {
            enableFlight(p);

            if (p.isFlying()) {
                if (dist >= r * 0.8 && warnedEdge.add(id)) {
                    p.sendMessage(color("&eYou are near the edge of your flight zone."));
                }
                if (dist < r * 0.8) warnedEdge.remove(id);
            }

        } else {
            disableFlight(p);
        }
    }

    private void enableFlight(Player p) {
        if (flying.add(p.getUniqueId())) {
            p.setAllowFlight(true);
            p.sendMessage(color("&aFlight enabled."));
        }
    }

    private void disableFlight(Player p) {
        if (flying.remove(p.getUniqueId())) {
            boolean wasFlying = p.isFlying();
            p.setAllowFlight(false);
            p.setFlying(false);
            if (wasFlying) {
                p.sendMessage(color("&cFlight disabled."));
            }
        }
        warnedEdge.remove(p.getUniqueId());
    }

    /* -------------------- HOLOGRAM -------------------- */

    private List<ArmorStand> spawnHologram(Location l, double r, String ownerName) {
        List<ArmorStand> stands = new ArrayList<>();
        Location baseLoc = l.clone().add(0.5, 2.7, 0.5);
        
        // Line 1: Owner name
        stands.add(baseLoc.getWorld().spawn(baseLoc.clone(), ArmorStand.class, a -> {
            a.setVisible(false);
            a.setGravity(false);
            a.setMarker(true);
            a.setInvulnerable(true);
            a.setCustomNameVisible(true);
            a.setCustomName(color("&b" + ownerName + "'s Flight Anchor"));
        }));
        
        // Line 2: Radius
        stands.add(baseLoc.getWorld().spawn(baseLoc.clone().subtract(0, 0.25, 0), ArmorStand.class, a -> {
            a.setVisible(false);
            a.setGravity(false);
            a.setMarker(true);
            a.setInvulnerable(true);
            a.setCustomNameVisible(true);
            a.setCustomName(color("&7Radius: &e" + (int) r + " blocks"));
        }));
        
        // Line 3: Instruction
        stands.add(baseLoc.getWorld().spawn(baseLoc.clone().subtract(0, 0.5, 0), ArmorStand.class, a -> {
            a.setVisible(false);
            a.setGravity(false);
            a.setMarker(true);
            a.setInvulnerable(true);
            a.setCustomNameVisible(true);
            a.setCustomName(color("&8Shift + Right Click with Netherite Block"));
        }));
        
        // Line 4: To increase radius
        stands.add(baseLoc.getWorld().spawn(baseLoc.clone().subtract(0, 0.75, 0), ArmorStand.class, a -> {
            a.setVisible(false);
            a.setGravity(false);
            a.setMarker(true);
            a.setInvulnerable(true);
            a.setCustomNameVisible(true);
            a.setCustomName(color("&8to increase radius"));
        }));
        
        return stands;
    }

    private void updateHologram(UUID id, double r) {
        List<ArmorStand> stands = holograms.get(id);
        Player owner = Bukkit.getPlayer(id);
        if (stands != null && !stands.isEmpty() && owner != null) {
            // Update line 1 (owner name)
            if (stands.size() > 0 && stands.get(0) != null && !stands.get(0).isDead()) {
                stands.get(0).setCustomName(color("&b" + owner.getName() + "'s Flight Anchor"));
            }
            // Update line 2 (radius)
            if (stands.size() > 1 && stands.get(1) != null && !stands.get(1).isDead()) {
                stands.get(1).setCustomName(color("&7Radius: &e" + (int) r + " blocks"));
            }
        }
    }

    /* -------------------- STORAGE -------------------- */

    private UUID findOwner(Location l) {
        for (UUID id : anchors.keySet()) {
            if (anchors.get(id).equals(l)) return id;
        }
        return null;
    }

    private void saveAnchors() {
        FileConfiguration c = getConfig();
        c.set("anchors", null);

        for (UUID id : anchors.keySet()) {
            Location l = anchors.get(id);
            String p = "anchors." + id;
            c.set(p + ".world", l.getWorld().getName());
            c.set(p + ".x", l.getX());
            c.set(p + ".y", l.getY());
            c.set(p + ".z", l.getZ());
            c.set(p + ".radius", radii.get(id));
        }
        saveConfig();
    }

    private void loadAnchors() {
        FileConfiguration c = getConfig();
        if (!c.contains("anchors")) return;

        for (String k : c.getConfigurationSection("anchors").getKeys(false)) {
            UUID id = UUID.fromString(k);
            World w = Bukkit.getWorld(c.getString("anchors." + k + ".world"));
            if (w == null) continue;

            Location l = new Location(
                    w,
                    c.getDouble("anchors." + k + ".x"),
                    c.getDouble("anchors." + k + ".y"),
                    c.getDouble("anchors." + k + ".z")
            );

            double r = c.getDouble("anchors." + k + ".radius");
            Player owner = Bukkit.getPlayer(id);

            anchors.put(id, l);
            radii.put(id, r);
            holograms.put(id, spawnHologram(
                    l,
                    r,
                    owner != null ? owner.getName() : "Player"
            ));
        }
    }
}
