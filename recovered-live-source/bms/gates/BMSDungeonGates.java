/*
 * Decompiled with CFR 0.152.
 */
package bms.gates;

import bms.gates.KeyCheckoutAudit;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.playavalon.mythicdungeons.MythicDungeons;
import net.playavalon.mythicdungeons.api.events.dungeon.DungeonStartEvent;
import net.playavalon.mythicdungeons.api.parents.dungeons.AbstractDungeon;
import net.playavalon.mythicdungeons.api.party.IDungeonParty;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

public final class BMSDungeonGates
extends JavaPlugin
implements CommandExecutor,
Listener {
    NamespacedKey tag;
    MythicDungeons md;
    final Map<UUID, Long> clicks = new HashMap<UUID, Long>();

    public void onEnable() {
        this.saveDefaultConfig();
        this.tag = new NamespacedKey((Plugin)this, "dungeon_key");
        this.md = MythicDungeons.inst();
        this.getCommand("bmsgate").setExecutor((CommandExecutor)this);
        Bukkit.getPluginManager().registerEvents((Listener)this, (Plugin)this);
        new BukkitRunnable(this){
            int tries;
            final /* synthetic */ BMSDungeonGates this$0;
            {
                BMSDungeonGates bMSDungeonGates2 = bMSDungeonGates;
                Objects.requireNonNull(bMSDungeonGates2);
                this.this$0 = bMSDungeonGates2;
            }

            public void run() {
                if (this.this$0.getConfig().getConfigurationSection("dungeons").getKeys(false).stream().allMatch(string -> this.this$0.dungeon((String)string) != null)) {
                    this.this$0.register();
                    this.cancel();
                } else if (++this.tries == 90) {
                    this.this$0.getLogger().severe("Dungeon gates could not find all three maps");
                    this.cancel();
                }
            }
        }.runTaskTimer((Plugin)this, 20L, 40L);
    }

    @EventHandler
    public void entered(DungeonStartEvent dungeonStartEvent) {
        if (this.cfg(dungeonStartEvent.getInstance().getDungeon().getWorldName()) == null) {
            return;
        }
        dungeonStartEvent.getInstance().messagePlayers("\u00a7eYou can leave this dungeon anytime with \u00a7f/dungeon leave\u00a7e.");
    }

    ConfigurationSection cfg(String string) {
        return this.getConfig().getConfigurationSection("dungeons." + string);
    }

    AbstractDungeon dungeon(String string) {
        return this.md.getAllDungeons().stream().filter(abstractDungeon -> abstractDungeon.getWorldName().equals(string)).findFirst().orElse(null);
    }

    ItemStack key(String string) {
        ItemStack itemStack = new ItemStack(Material.TRIPWIRE_HOOK);
        ItemMeta itemMeta = itemStack.getItemMeta();
        itemMeta.setDisplayName("\u00a7b" + this.cfg(string).getString("name") + " Key");
        itemMeta.setLore(List.of("\u00a77One party entry \u2022 up to 4 players", "\u00a77Consumed from the leader after ready check."));
        itemMeta.getPersistentDataContainer().set(this.tag, PersistentDataType.STRING, (Object)string);
        itemStack.setItemMeta(itemMeta);
        return itemStack;
    }

    void register() {
        for (String string : this.getConfig().getConfigurationSection("dungeons").getKeys(false)) {
            AbstractDungeon abstractDungeon = this.dungeon(string);
            if (abstractDungeon == null) continue;
            abstractDungeon.getConfig().set("BMS.OneUseKey", (Object)true);
            abstractDungeon.getConfig().set("AccessKeys.Consume", (Object)true);
            abstractDungeon.getConfig().set("AccessKeys.LeaderOnly", (Object)true);
            abstractDungeon.getConfig().set("ReadyCheckOnCommand", (Object)true);
            abstractDungeon.getConfig().set("ReadyCheckRequireLeader", (Object)true);
            abstractDungeon.getValidKeys().clear();
            abstractDungeon.addAccessKey(this.key(string), null);
            abstractDungeon.saveConfig();
            NamespacedKey namespacedKey = new NamespacedKey((Plugin)this, "key_" + string.toLowerCase(Locale.ROOT));
            Bukkit.removeRecipe((NamespacedKey)namespacedKey);
            ShapedRecipe shapedRecipe = new ShapedRecipe(namespacedKey, this.key(string));
            shapedRecipe.shape(new String[]{" E ", "DCD", " H "});
            shapedRecipe.setIngredient('E', Material.ENDER_PEARL);
            shapedRecipe.setIngredient('D', Material.DIAMOND);
            shapedRecipe.setIngredient('C', Material.valueOf((String)this.cfg(string).getString("ingredient")));
            shapedRecipe.setIngredient('H', Material.TRIPWIRE_HOOK);
            Bukkit.addRecipe((Recipe)shapedRecipe);
        }
        this.getLogger().info("Registered 3 dungeon entry keys and crafting recipes; native leader ready checks enabled.");
    }

    boolean valid(AbstractDungeon abstractDungeon, ItemStack itemStack) {
        return itemStack != null && itemStack.getType() != Material.AIR && abstractDungeon.isValidKey(itemStack, null) != null;
    }

    boolean held(AbstractDungeon abstractDungeon, Player player) {
        return this.valid(abstractDungeon, player.getInventory().getItemInMainHand()) || this.valid(abstractDungeon, player.getInventory().getItemInOffHand());
    }

    YamlConfiguration bosses() {
        return YamlConfiguration.loadConfiguration((File)new File(this.getDataFolder().getParentFile(), "BMSBossRuns/config.yml"));
    }

    public boolean onCommand(CommandSender commandSender, Command command, String string, String[] stringArray) {
        if (stringArray.length > 0 && Set.of("audit", "reload", "key", "checkoutaudit").contains(stringArray[0].toLowerCase(Locale.ROOT))) {
            if (!commandSender.hasPermission("bmsgates.admin")) {
                commandSender.sendMessage("\u00a7cNo permission.");
                return true;
            }
            if (stringArray[0].equalsIgnoreCase("reload")) {
                this.reloadConfig();
                this.register();
                commandSender.sendMessage("Dungeon gates reloaded.");
                return true;
            }
            if (stringArray[0].equalsIgnoreCase("key") && stringArray.length > 1 && this.cfg(stringArray[1]) != null) {
                Player player;
                Player player2;
                Object object = stringArray.length > 2 ? Bukkit.getPlayerExact((String)stringArray[2]) : (player2 = commandSender instanceof Player ? (player = (Player)commandSender) : null);
                if (player2 != null) {
                    player2.getInventory().addItem(new ItemStack[]{this.key(stringArray[1])}).values().forEach(itemStack -> player2.getWorld().dropItemNaturally(player2.getLocation(), itemStack));
                }
                return true;
            }
            if (stringArray[0].equalsIgnoreCase("checkoutaudit")) {
                ArrayList<AbstractDungeon> arrayList = new ArrayList<AbstractDungeon>();
                for (Object object : this.getConfig().getConfigurationSection("dungeons").getKeys(false)) {
                    arrayList.add(this.dungeon((String)object));
                }
                ConfigurationSection configurationSection = this.bosses().getConfigurationSection("bosses");
                for (String string2 : configurationSection.getKeys(false)) {
                    arrayList.add(this.dungeon("BMS_" + string2));
                }
                KeyCheckoutAudit.run(commandSender, arrayList);
                return true;
            }
            if (stringArray[0].equalsIgnoreCase("audit")) {
                AbstractDungeon abstractDungeon;
                for (String string3 : this.getConfig().getConfigurationSection("dungeons").getKeys(false)) {
                    abstractDungeon = this.dungeon(string3);
                    boolean bl = abstractDungeon != null && this.valid(abstractDungeon, this.key(string3));
                    boolean bl2 = false;
                    for (String string4 : this.getConfig().getConfigurationSection("dungeons").getKeys(false)) {
                        if (string4.equals(string3) || abstractDungeon == null) continue;
                        bl2 |= this.valid(abstractDungeon, this.key(string4));
                    }
                    commandSender.sendMessage(string3 + ": ownKey=" + bl + " rejectsOtherKeys=" + !bl2 + " rejectsVanillaHook=" + (abstractDungeon != null && !this.valid(abstractDungeon, new ItemStack(Material.TRIPWIRE_HOOK))) + " nativeKeyCount=" + (abstractDungeon == null ? 0 : abstractDungeon.getValidKeys().size()));
                }
                for (String string3 : this.getConfig().getConfigurationSection("posts").getKeys(false)) {
                    abstractDungeon = this.getConfig().getConfigurationSection("posts." + string3);
                    World world = Bukkit.getWorld((String)abstractDungeon.getString("world"));
                    Location location = world == null ? null : new Location(world, abstractDungeon.getDouble("x"), abstractDungeon.getDouble("y"), abstractDungeon.getDouble("z"));
                    commandSender.sendMessage("Post " + string3 + ": world=" + (world != null) + " floor=" + (location != null && !location.clone().subtract(0.0, 1.0, 0.0).getBlock().isPassable()) + " room=" + (location != null && location.getBlock().isPassable() && location.clone().add(0.0, 1.0, 0.0).getBlock().isPassable()));
                }
                return true;
            }
        }
        if (!(commandSender instanceof Player)) {
            return true;
        }
        Player player = (Player)commandSender;
        if (stringArray.length != 1) {
            player.sendMessage("\u00a7eVisit the dungeon wardens or the Boss Gatekeeper. Hold the matching key when clicking.");
            return true;
        }
        String string5 = stringArray[0];
        if (!string5.equals("boss") && this.cfg(string5) == null) {
            return true;
        }
        if (this.md.isPlayerInDungeon(player)) {
            player.sendMessage("\u00a7cLeave your current dungeon first.");
            return true;
        }
        IDungeonParty iDungeonParty = this.md.getMythicPlayer(player).getDungeonParty();
        if (iDungeonParty != null && iDungeonParty.getLeader() != null && !iDungeonParty.getLeader().getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage("\u00a7c\u00a7lPARTY LEADER REQUIRED! \u00a7cAsk your party leader to hold the matching key and click the NPC.");
            return true;
        }
        long l = System.currentTimeMillis();
        if (l - this.clicks.getOrDefault(player.getUniqueId(), 0L) < 1500L) {
            return true;
        }
        this.clicks.put(player.getUniqueId(), l);
        AbstractDungeon abstractDungeon = null;
        if (string5.equals("boss")) {
            YamlConfiguration yamlConfiguration = this.bosses();
            ConfigurationSection configurationSection = yamlConfiguration.getConfigurationSection("bosses");
            if (configurationSection != null) {
                for (ItemStack itemStack2 : List.of(player.getInventory().getItemInMainHand(), player.getInventory().getItemInOffHand())) {
                    AbstractDungeon abstractDungeon2;
                    String string6;
                    if (!itemStack2.hasItemMeta() || (string6 = (String)itemStack2.getItemMeta().getPersistentDataContainer().get(new NamespacedKey("bmsbossruns", "boss_key"), PersistentDataType.STRING)) == null || !configurationSection.isConfigurationSection(string6) || (abstractDungeon2 = this.dungeon("BMS_" + string6)) == null || !this.valid(abstractDungeon2, itemStack2)) continue;
                    abstractDungeon = abstractDungeon2;
                    break;
                }
            }
        } else {
            AbstractDungeon abstractDungeon3 = this.dungeon(string5);
            if (abstractDungeon3 != null && this.held(abstractDungeon3, player)) {
                abstractDungeon = abstractDungeon3;
            }
        }
        if (abstractDungeon == null) {
            player.sendMessage((String)(string5.equals("boss") ? "\u00a7c\u00a7lMISSING BOSS KEY! \u00a7cYou need the specific key for the boss you want to enter. Hold that key and click this NPC." : "\u00a7c\u00a7lKEY REQUIRED! \u00a7cYou need to hold a " + this.cfg(string5).getString("name") + " Key for this dungeon. Obtain that specific key, hold it, then click this warden."));
            return true;
        }
        player.sendMessage("\u00a7bChecking your party for " + ChatColor.stripColor((String)ChatColor.translateAlternateColorCodes((char)'&', (String)abstractDungeon.getConfig().getString("General.DisplayName", abstractDungeon.getWorldName()))) + "...");
        this.md.sendToDungeon(player, abstractDungeon.getWorldName());
        return true;
    }
}

