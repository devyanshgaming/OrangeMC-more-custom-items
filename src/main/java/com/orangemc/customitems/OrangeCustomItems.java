package com.orangemc.customitems;

import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class OrangeCustomItems extends JavaPlugin implements Listener {
    private NamespacedKey itemIdKey;
    private NamespacedKey usesKey;
    private NamespacedKey infernoProjectileKey;
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final Map<UUID, Location> recallAnchors = new HashMap<>();
    private final Map<UUID, Integer> recallTasks = new HashMap<>();
    private final Map<UUID, Location> channelStarts = new HashMap<>();

    @Override public void onEnable() {
        itemIdKey = new NamespacedKey(this, "custom_item_id");
        usesKey = new NamespacedKey(this, "remaining_uses");
        infernoProjectileKey = new NamespacedKey(this, "inferno_orb");
        loadRecallData();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("OrangeCustomItems enabled: vanilla-texture items are ready.");
    }

    @Override public void onDisable() {
        recallTasks.values().forEach(getServer().getScheduler()::cancelTask);
        saveRecallData();
    }

    public ItemStack createItem(String id) {
        return switch (id.toLowerCase()) {
            case "triple_totem" -> makeTripleTotem();
            case "golden_apple_plus" -> makeGoldenApplePlus();
            case "ender_pearl_plus" -> makeSimple(Material.ENDER_PEARL, "&b&lEnder Pearl+", "&7Travels farther than a normal pearl.", "&eCooldown: &f12 seconds");
            case "recall_crystal" -> makeSimple(Material.AMETHYST_SHARD, "&d&lRecall Crystal", "&7Right-click once to mark a location.", "&7Right-click again to return after 5 seconds.", "&eCooldown: &f5 minutes");
            case "berserker_dust" -> makeSimple(Material.BLAZE_POWDER, "&c&lBerserker Dust", "&7Strength II for 8 seconds.", "&7Also inflicts Weakness I for 8 seconds.", "&eCooldown: &f90 seconds");
            case "inferno_orb" -> makeSimple(Material.FIRE_CHARGE, "&6&lInferno Orb", "&7Throw to burst into flames.", "&7Up to 3 hearts damage in a 4-block radius.", "&7Ignites targets for 3 seconds.", "&eCooldown: &f45 seconds");
            default -> null;
        };
    }

    private ItemStack makeSimple(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(color(name));
        meta.setLore(java.util.Arrays.stream(lore).map(this::color).toList());
        meta.getPersistentDataContainer().set(itemIdKey, PersistentDataType.STRING, idFromName(name));
        item.setItemMeta(meta);
        return item;
    }

    private String idFromName(String name) {
        return switch (ChatColor.stripColor(color(name))) {
            case "Triple Totem" -> "triple_totem";
            case "Golden Apple+" -> "golden_apple_plus";
            case "Ender Pearl+" -> "ender_pearl_plus";
            case "Recall Crystal" -> "recall_crystal";
            case "Berserker Dust" -> "berserker_dust";
            case "Inferno Orb" -> "inferno_orb";
            default -> "unknown";
        };
    }

    private ItemStack makeTripleTotem() {
        ItemStack item = new ItemStack(Material.TOTEM_OF_UNDYING);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(color("&6&lTriple Totem"));
        meta.setLore(List.of(color("&7A totem with three lives."), color("&eRemaining uses: &f3"), color("&8Must be held in the offhand.")));
        meta.getPersistentDataContainer().set(itemIdKey, PersistentDataType.STRING, "triple_totem");
        meta.getPersistentDataContainer().set(usesKey, PersistentDataType.INTEGER, 3);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack makeGoldenApplePlus() {
        return makeSimple(Material.GOLDEN_APPLE, "&6&lGolden Apple+", "&7A stronger golden apple.", "&eGrants 4 extra hearts of absorption for 2 minutes.");
    }

    private String itemId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(itemIdKey, PersistentDataType.STRING);
    }

    @EventHandler(ignoreCancelled = true)
    public void onResurrect(EntityResurrectEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        ItemStack used = event.getHand() == EquipmentSlot.OFF_HAND ? player.getInventory().getItemInOffHand() : player.getInventory().getItemInMainHand();
        if (!"triple_totem".equals(itemId(used))) return;
        if (event.getHand() != EquipmentSlot.OFF_HAND) {
            event.setCancelled(true);
            player.sendMessage(color("&cTriple Totem only works in your offhand."));
            return;
        }
        ItemMeta meta = used.getItemMeta();
        Integer remaining = meta.getPersistentDataContainer().get(usesKey, PersistentDataType.INTEGER);
        int uses = remaining == null ? 3 : remaining;
        if (uses <= 1) {
            player.getInventory().setItemInOffHand(new ItemStack(Material.AIR));
            player.sendMessage(color("&6Your Triple Totem has used its final charge!"));
        } else {
            int next = uses - 1;
            meta.getPersistentDataContainer().set(usesKey, PersistentDataType.INTEGER, next);
            meta.setLore(List.of(color("&7A totem with three lives."), color("&eRemaining uses: &f" + next), color("&8Must be held in the offhand.")));
            used.setItemMeta(meta);
            player.getInventory().setItemInOffHand(used);
            player.sendMessage(color("&6Triple Totem activated! &e" + next + " uses remaining."));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        if (!"golden_apple_plus".equals(itemId(event.getItem()))) return;
        Player player = event.getPlayer();
        getServer().getScheduler().runTask(this, () -> {
            if (!player.isOnline()) return;
            player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 120 * 20, 1, false, true, true));
            player.sendMessage(color("&6Golden Apple+ consumed: &e4 extra hearts of absorption for 2 minutes!"));
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;
        Player player = event.getPlayer();
        ItemStack held = event.getItem();
        String id = itemId(held);
        if (id == null || id.equals("golden_apple_plus") || id.equals("triple_totem")) return;
        switch (id) {
            case "ender_pearl_plus" -> { event.setCancelled(true); useEnderPearlPlus(player, held); }
            case "recall_crystal" -> { event.setCancelled(true); useRecallCrystal(player); }
            case "berserker_dust" -> { event.setCancelled(true); useBerserkerDust(player, held); }
            case "inferno_orb" -> { event.setCancelled(true); useInfernoOrb(player, held); }
            default -> { }
        }
    }

    private void useEnderPearlPlus(Player player, ItemStack held) {
        if (!ready(player, "ender_pearl_plus", 12)) return;
        EnderPearl pearl = player.launchProjectile(EnderPearl.class);
        pearl.setVelocity(player.getEyeLocation().getDirection().normalize().multiply(1.5));
        consumeOne(player, held);
        startCooldown(player, "ender_pearl_plus", 12);
        player.sendMessage(color("&bEnder Pearl+ launched!"));
    }

    private void useRecallCrystal(Player player) {
        if (!ready(player, "recall_crystal", 300)) return;
        UUID uuid = player.getUniqueId();
        Location anchor = recallAnchors.get(uuid);
        if (anchor == null || anchor.getWorld() == null) {
            recallAnchors.put(uuid, player.getLocation().clone());
            saveRecallData();
            player.sendMessage(color("&dRecall location saved. Right-click again to return."));
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.4f);
            return;
        }
        if (recallTasks.containsKey(uuid)) {
            player.sendMessage(color("&cRecall is already charging."));
            return;
        }
        Location start = player.getLocation().clone();
        Location destination = anchor.clone();
        channelStarts.put(uuid, start);
        player.sendMessage(color("&dRecall charging... do not move or take damage for 5 seconds."));
        int task = getServer().getScheduler().scheduleSyncDelayedTask(this, () -> {
            recallTasks.remove(uuid);
            channelStarts.remove(uuid);
            if (!player.isOnline()) return;
            if (destination.getWorld() == null || !player.teleport(destination)) {
                player.sendMessage(color("&cRecall failed. The destination may be blocked or protected."));
                return;
            }
            recallAnchors.remove(uuid);
            startCooldown(player, "recall_crystal", 300);
            saveRecallData();
            player.playSound(player.getLocation(), Sound.ITEM_CHORUS_FRUIT_TELEPORT, 1f, 0.8f);
            player.sendMessage(color("&dRecall successful! Your saved location has been cleared."));
        }, 100L);
        recallTasks.put(uuid, task);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        if (!recallTasks.containsKey(uuid) || event.getTo() == null) return;
        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ()) cancelRecall(event.getPlayer(), "You moved; recall cancelled.");
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && recallTasks.containsKey(player.getUniqueId())) cancelRecall(player, "You took damage; recall cancelled.");
    }

    private void cancelRecall(Player player, String message) {
        UUID uuid = player.getUniqueId();
        Integer task = recallTasks.remove(uuid);
        if (task != null) getServer().getScheduler().cancelTask(task);
        channelStarts.remove(uuid);
        player.sendMessage(color("&c" + message));
    }

    private void useBerserkerDust(Player player, ItemStack held) {
        if (!ready(player, "berserker_dust", 90)) return;
        consumeOne(player, held);
        player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 8 * 20, 1, false, true, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 8 * 20, 0, false, true, true));
        startCooldown(player, "berserker_dust", 90);
        player.getWorld().spawnParticle(Particle.ANGRY_VILLAGER, player.getLocation().add(0, 1, 0), 12, 0.5, 0.5, 0.5, 0.05);
        player.playSound(player.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1f, 0.8f);
        player.sendMessage(color("&cBerserker power! &7Strength II and Weakness I for 8 seconds."));
    }

    private void useInfernoOrb(Player player, ItemStack held) {
        if (!ready(player, "inferno_orb", 45)) return;
        Snowball orb = player.launchProjectile(Snowball.class);
        orb.setItem(new ItemStack(Material.FIRE_CHARGE));
        orb.getPersistentDataContainer().set(infernoProjectileKey, PersistentDataType.BYTE, (byte) 1);
        orb.setVelocity(player.getEyeLocation().getDirection().normalize().multiply(1.25));
        consumeOne(player, held);
        startCooldown(player, "inferno_orb", 45);
        player.playSound(player.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1f, 0.9f);
        player.sendMessage(color("&6Inferno Orb thrown!"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        if (!(projectile instanceof Snowball) || !projectile.getPersistentDataContainer().has(infernoProjectileKey, PersistentDataType.BYTE)) return;
        Location center = projectile.getLocation();
        World world = center.getWorld();
        Entity shooter = projectile.getShooter() instanceof Entity entity ? entity : null;
        world.spawnParticle(Particle.FLAME, center, 45, 1.1, 0.6, 1.1, 0.04);
        world.spawnParticle(Particle.SMOKE, center, 20, 0.8, 0.4, 0.8, 0.03);
        world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.25f);
        for (Entity nearby : world.getNearbyEntities(center, 4, 4, 4)) {
            if (!(nearby instanceof LivingEntity target) || target == shooter || target.isDead()) continue;
            if (target.getLocation().distanceSquared(center) > 16) continue;
            target.damage(6.0, shooter); // 3 hearts maximum base damage
            target.setFireTicks(Math.max(target.getFireTicks(), 60));
        }
        projectile.remove();
    }

    private boolean ready(Player player, String id, int seconds) {
        long until = cooldowns.getOrDefault(key(player, id), 0L);
        long left = until - System.currentTimeMillis();
        if (left <= 0) return true;
        player.sendMessage(color("&c" + id.replace('_', ' ') + " cooldown: " + ((left + 999) / 1000) + "s"));
        return false;
    }

    private void startCooldown(Player player, String id, int seconds) {
        cooldowns.put(key(player, id), System.currentTimeMillis() + seconds * 1000L);
    }

    private UUID key(Player player, String id) {
        return UUID.nameUUIDFromBytes((player.getUniqueId() + ":" + id).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private void consumeOne(Player player, ItemStack held) {
        if (player.getGameMode() == org.bukkit.GameMode.CREATIVE) return;
        ItemStack inHand = player.getInventory().getItemInMainHand();
        if (!java.util.Objects.equals(itemId(inHand), itemId(held))) return;
        if (inHand.getAmount() <= 1) player.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
        else inHand.setAmount(inHand.getAmount() - 1);
    }

    private void loadRecallData() {
        for (String key : getConfig().getConfigurationSection("recall-anchors") == null ? java.util.Set.<String>of() : getConfig().getConfigurationSection("recall-anchors").getKeys(false)) {
            try {
                Location loc = getConfig().getLocation("recall-anchors." + key);
                if (loc != null) recallAnchors.put(UUID.fromString(key), loc);
            } catch (IllegalArgumentException ignored) { }
        }
    }

    private void saveRecallData() {
        getConfig().set("recall-anchors", null);
        for (UUID uuid : recallAnchors.keySet()) getConfig().set("recall-anchors." + uuid, recallAnchors.get(uuid));
        saveConfig();
    }

    @EventHandler public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        Integer task = recallTasks.remove(uuid);
        if (task != null) getServer().getScheduler().cancelTask(task);
        channelStarts.remove(uuid);
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("oci")) return false;
        if (!sender.hasPermission("orangecustomitems.admin")) { sender.sendMessage(color("&cYou don't have permission.")); return true; }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            Player target = getServer().getPlayerExact(args[1]);
            if (target == null) { sender.sendMessage(color("&cPlayer not found or offline.")); return true; }
            ItemStack item = createItem(args[2]);
            if (item == null) { sender.sendMessage(color("&cUnknown item ID.")); return true; }
            var leftovers = target.getInventory().addItem(item);
            leftovers.values().forEach(stack -> target.getWorld().dropItemNaturally(target.getLocation(), stack));
            sender.sendMessage(color("&aGave " + args[2] + " to " + target.getName() + "."));
            return true;
        }
        sender.sendMessage(color("&eUsage: /oci give <player> <triple_totem|golden_apple_plus|ender_pearl_plus|recall_crystal|berserker_dust|inferno_orb>"));
        return true;
    }

    private String color(String text) { return ChatColor.translateAlternateColorCodes('&', text); }
}
