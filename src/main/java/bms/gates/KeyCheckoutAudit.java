package bms.gates;
import java.lang.reflect.Proxy;
import java.util.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import net.playavalon.mythicdungeons.api.parents.dungeons.AbstractDungeon;
import net.playavalon.mythicdungeons.api.party.IDungeonParty;
import net.playavalon.mythicdungeons.utility.helpers.BMSOneUseKeys;

/** Tests actual native entry methods with copy-returning fake inventories; never uses a player item. */
public final class KeyCheckoutAudit {
  static void require(boolean b,String why){if(!b)throw new IllegalStateException(why);}
  static final class Fake {
    final ItemStack[] items=new ItemStack[41];final Player player;
    Fake(boolean op){
      PlayerInventory inventory=(PlayerInventory)Proxy.newProxyInstance(PlayerInventory.class.getClassLoader(),new Class[]{PlayerInventory.class},(proxy,method,args)->switch(method.getName()){
        case "getSize"->41;case "getItem"->items[(Integer)args[0]]==null?null:items[(Integer)args[0]].clone();
        case "setItem"->{items[(Integer)args[0]]=args[1]==null?null:((ItemStack)args[1]).clone();yield null;}
        case "getContents"->Arrays.stream(items).map(i->i==null?null:i.clone()).toArray(ItemStack[]::new);
        default->throw new IllegalStateException("Unexpected inventory call "+method.getName());
      });
      Player[] self=new Player[1];player=(Player)Proxy.newProxyInstance(Player.class.getClassLoader(),new Class[]{Player.class},(proxy,method,args)->switch(method.getName()){
        case "getInventory"->inventory;case "isOp","hasPermission"->op;case "getName"->"BMS_Synthetic_Key_Test";
        case "getPlayer"->self[0];case "sendMessage"->null;case "getUniqueId"->UUID.fromString("c3acf66a-511b-4282-9206-0c0e06d0e313");
        default->throw new IllegalStateException("Unexpected player call "+method.getName());
      });self[0]=player;
    }
    int amount(int slot){return items[slot]==null?0:items[slot].getAmount();}
  }
  public static void run(CommandSender out,List<AbstractDungeon> maps){
    try{
      require(maps.size()==9,"Expected nine managed entries");int tests=0;
      for(int n=0;n<maps.size();n++){
        AbstractDungeon d=maps.get(n);require(BMSOneUseKeys.managed(d),"Missing strict key guard for "+d.getWorldName());
        ItemStack key=d.getValidKeys().getFirst().clone(),wrong=maps.get((n+1)%maps.size()).getValidKeys().getFirst().clone();
        for(boolean op:List.of(false,true)){
          Fake f=new Fake(op);f.items[0]=wrong;require(!d.checkKeys(f.player,null),"Wrong key accepted");
          f.items[0]=key.clone();f.items[0].setAmount(2);require(d.checkKeys(f.player,null)&&d.checkKeys(f.player,null)&&f.amount(0)==2,"Checking charged a key");
          d.consumeKeys(f.player,null);require(f.amount(0)==1,"First entry did not consume exactly one");
          d.consumeKeys(f.player,null);require(f.amount(0)==0&&!d.checkKeys(f.player,null),"Second entry did not consume last key");tests+=4;
        }
        Fake leader=new Fake(true),member=new Fake(false);leader.items[40]=key.clone();leader.items[40].setAmount(3);member.items[0]=key.clone();member.items[0].setAmount(4);
        IDungeonParty party=(IDungeonParty)Proxy.newProxyInstance(IDungeonParty.class.getClassLoader(),new Class[]{IDungeonParty.class},(proxy,method,args)->switch(method.getName()){
          case "getLeader"->leader.player;case "getPlayers"->List.of(leader.player,member.player);
          default->throw new IllegalStateException("Unexpected party call "+method.getName());
        });
        require(d.checkKeys(party,null),"Party key check failed");d.consumeKeys(party,null);require(leader.amount(40)==2&&member.amount(0)==4,"Party was over/undercharged");tests++;
      }
      out.sendMessage("BMS KEY CHECKOUT AUDIT PASS: maps=9 checks="+tests+" normalAndAdmin=true copyReturningInventories=true checkDoesNotConsume=true onePerEntry=true lastKeyRemoved=true wrongKeyRejected=true offhand=true partyChargedOnce=true noRealPlayerItemsUsed=true");
    }catch(Throwable ex){out.sendMessage("BMS KEY CHECKOUT AUDIT FAILED: "+ex);org.bukkit.Bukkit.getLogger().log(java.util.logging.Level.SEVERE,"BMS key checkout audit failed",ex);}
  }
}
