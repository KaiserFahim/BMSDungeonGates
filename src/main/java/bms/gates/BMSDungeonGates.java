package bms.gates;

import java.io.File;
import java.util.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import net.playavalon.mythicdungeons.api.events.dungeon.DungeonStartEvent;
import net.playavalon.mythicdungeons.utility.helpers.BMSOneUseKeys;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import net.playavalon.mythicdungeons.MythicDungeons;
import net.playavalon.mythicdungeons.api.parents.dungeons.AbstractDungeon;

/** NPC entry only; MythicDungeons owns party checks, key consumption and instances. */
public final class BMSDungeonGates extends JavaPlugin implements CommandExecutor, Listener {
  NamespacedKey tag; MythicDungeons md; final Map<UUID,Long> clicks=new HashMap<>();
  public void onEnable(){
    saveDefaultConfig();tag=new NamespacedKey(this,"dungeon_key");md=MythicDungeons.inst();
    getCommand("bmsgate").setExecutor(this);Bukkit.getPluginManager().registerEvents(this,this);
    new BukkitRunnable(){int tries;public void run(){
      if(getConfig().getConfigurationSection("dungeons").getKeys(false).stream().allMatch(id->dungeon(id)!=null)){register();cancel();}
      else if(++tries==90){getLogger().severe("Dungeon gates could not find all three maps");cancel();}
    }}.runTaskTimer(this,20,40);
  }

  @EventHandler public void entered(DungeonStartEvent event){
    if(cfg(event.getInstance().getDungeon().getWorldName())==null)return;
    event.getInstance().messagePlayers("§eYou can leave this dungeon anytime with §f/dungeon leave§e.");
  }
  ConfigurationSection cfg(String id){return getConfig().getConfigurationSection("dungeons."+id);}
  AbstractDungeon dungeon(String id){return md.getAllDungeons().stream().filter(d->d.getWorldName().equals(id)).findFirst().orElse(null);}
  ItemStack key(String id){
    ItemStack key=new ItemStack(Material.TRIPWIRE_HOOK);ItemMeta meta=key.getItemMeta();
    meta.setDisplayName("§b"+cfg(id).getString("name")+" Key");
    meta.setLore(List.of("§7One party entry • up to 4 players","§7Consumed from the leader after ready check."));
    meta.getPersistentDataContainer().set(tag,PersistentDataType.STRING,id);key.setItemMeta(meta);return key;
  }
  void register(){
    for(String id:getConfig().getConfigurationSection("dungeons").getKeys(false)){
      AbstractDungeon d=dungeon(id);if(d==null)continue;
      d.getConfig().set("BMS.OneUseKey",true);d.getConfig().set("AccessKeys.Consume",true);d.getConfig().set("AccessKeys.LeaderOnly",true);
      d.getConfig().set("ReadyCheckOnCommand",true);d.getConfig().set("ReadyCheckRequireLeader",true);
      d.getValidKeys().clear();d.addAccessKey(key(id),null);d.saveConfig();
      NamespacedKey name=new NamespacedKey(this,"key_"+id.toLowerCase(Locale.ROOT));Bukkit.removeRecipe(name);
      ShapedRecipe r=new ShapedRecipe(name,key(id));r.shape(" E ","DCD"," H ");
      r.setIngredient('E',Material.ENDER_PEARL);r.setIngredient('D',Material.DIAMOND);
      r.setIngredient('C',Material.valueOf(cfg(id).getString("ingredient")));r.setIngredient('H',Material.TRIPWIRE_HOOK);Bukkit.addRecipe(r);
    }
    getLogger().info("Registered 3 dungeon entry keys and crafting recipes; native leader ready checks enabled.");
  }
  boolean valid(AbstractDungeon d,ItemStack item){return item!=null&&item.getType()!=Material.AIR&&d.isValidKey(item,null)!=null;}
  boolean held(AbstractDungeon d,Player p){return valid(d,p.getInventory().getItemInMainHand())||valid(d,p.getInventory().getItemInOffHand());}
  YamlConfiguration bosses(){return YamlConfiguration.loadConfiguration(new File(getDataFolder().getParentFile(),"BMSBossRuns/config.yml"));}
  public boolean onCommand(CommandSender sender,Command command,String label,String[] a){
    if(a.length>0&&Set.of("audit","reload","key","checkoutaudit").contains(a[0].toLowerCase(Locale.ROOT))){
      if(!sender.hasPermission("bmsgates.admin")){sender.sendMessage("§cNo permission.");return true;}
      if(a[0].equalsIgnoreCase("reload")){reloadConfig();register();sender.sendMessage("Dungeon gates reloaded.");return true;}
      if(a[0].equalsIgnoreCase("key")&&a.length>1&&cfg(a[1])!=null){
        Player target=a.length>2?Bukkit.getPlayerExact(a[2]):sender instanceof Player p?p:null;
        if(target!=null)target.getInventory().addItem(key(a[1])).values().forEach(i->target.getWorld().dropItemNaturally(target.getLocation(),i));return true;
      }
      if(a[0].equalsIgnoreCase("checkoutaudit")){
        java.util.List<AbstractDungeon> maps=new java.util.ArrayList<>();
        for(String id:getConfig().getConfigurationSection("dungeons").getKeys(false))maps.add(dungeon(id));
        var configured=bosses().getConfigurationSection("bosses");
        for(String id:configured.getKeys(false))maps.add(dungeon("BMS_"+id));
        KeyCheckoutAudit.run(sender,maps);return true;
      }
      if(a[0].equalsIgnoreCase("audit")){
        for(String id:getConfig().getConfigurationSection("dungeons").getKeys(false)){
          AbstractDungeon d=dungeon(id);boolean own=d!=null&&valid(d,key(id)),other=false;
          for(String k:getConfig().getConfigurationSection("dungeons").getKeys(false))if(!k.equals(id)&&d!=null)other|=valid(d,key(k));
          sender.sendMessage(id+": ownKey="+own+" rejectsOtherKeys="+!other+" rejectsVanillaHook="+(d!=null&&!valid(d,new ItemStack(Material.TRIPWIRE_HOOK)))+" nativeKeyCount="+(d==null?0:d.getValidKeys().size()));
        }
        for(String id:getConfig().getConfigurationSection("posts").getKeys(false)){
          var c=getConfig().getConfigurationSection("posts."+id);World w=Bukkit.getWorld(c.getString("world"));
          Location loc=w==null?null:new Location(w,c.getDouble("x"),c.getDouble("y"),c.getDouble("z"));
          sender.sendMessage("Post "+id+": world="+(w!=null)+" floor="+(loc!=null&&!loc.clone().subtract(0,1,0).getBlock().isPassable())+" room="+(loc!=null&&loc.getBlock().isPassable()&&loc.clone().add(0,1,0).getBlock().isPassable()));
        }return true;
      }
    }
    if(!(sender instanceof Player p))return true;
    if(a.length!=1){p.sendMessage("§eVisit the dungeon wardens or the Boss Gatekeeper. Hold the matching key when clicking.");return true;}
    String id=a[0];if(!id.equals("boss")&&cfg(id)==null)return true;
    if(md.isPlayerInDungeon(p)){p.sendMessage("§cLeave your current dungeon first.");return true;}
    var party=md.getMythicPlayer(p).getDungeonParty();
    if(party!=null&&party.getLeader()!=null&&!party.getLeader().getUniqueId().equals(p.getUniqueId())){p.sendMessage("§c§lPARTY LEADER REQUIRED! §cAsk your party leader to hold the matching key and click the NPC.");return true;}
    long now=System.currentTimeMillis();if(now-clicks.getOrDefault(p.getUniqueId(),0L)<1500)return true;clicks.put(p.getUniqueId(),now);
    AbstractDungeon destination=null;
    if(id.equals("boss")){
      var config=bosses();var section=config.getConfigurationSection("bosses");
      if(section!=null)for(ItemStack item:List.of(p.getInventory().getItemInMainHand(),p.getInventory().getItemInOffHand())){
        if(!item.hasItemMeta())continue;
        String boss=item.getItemMeta().getPersistentDataContainer().get(new NamespacedKey("bmsbossruns","boss_key"),PersistentDataType.STRING);
        if(boss!=null&&section.isConfigurationSection(boss)){
          AbstractDungeon candidate=dungeon("BMS_"+boss);if(candidate!=null&&valid(candidate,item)){destination=candidate;break;}
        }
      }
    }else{AbstractDungeon d=dungeon(id);if(d!=null&&held(d,p))destination=d;}
    if(destination==null){p.sendMessage(id.equals("boss")?"§c§lMISSING BOSS KEY! §cYou need the specific key for the boss you want to enter. Hold that key and click this NPC.":"§c§lKEY REQUIRED! §cYou need to hold a "+cfg(id).getString("name")+" Key for this dungeon. Obtain that specific key, hold it, then click this warden.");return true;}
    p.sendMessage("§bChecking your party for "+ChatColor.stripColor(ChatColor.translateAlternateColorCodes('&',destination.getConfig().getString("General.DisplayName",destination.getWorldName())))+"...");
    md.sendToDungeon(p,destination.getWorldName());return true;
  }
}
