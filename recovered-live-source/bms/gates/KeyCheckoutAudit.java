/*
 * Decompiled with CFR 0.152.
 */
package bms.gates;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import net.playavalon.mythicdungeons.api.parents.dungeons.AbstractDungeon;
import net.playavalon.mythicdungeons.api.party.IDungeonParty;
import net.playavalon.mythicdungeons.utility.helpers.BMSOneUseKeys;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class KeyCheckoutAudit {
    static void require(boolean bl, String string) {
        if (!bl) {
            throw new IllegalStateException(string);
        }
    }

    public static void run(CommandSender commandSender, List<AbstractDungeon> list) {
        try {
            KeyCheckoutAudit.require(list.size() == 9, "Expected nine managed entries");
            int n = 0;
            for (int i = 0; i < list.size(); ++i) {
                Fake fake;
                AbstractDungeon abstractDungeon = list.get(i);
                KeyCheckoutAudit.require(BMSOneUseKeys.managed((AbstractDungeon)abstractDungeon), "Missing strict key guard for " + abstractDungeon.getWorldName());
                ItemStack itemStack = ((ItemStack)abstractDungeon.getValidKeys().getFirst()).clone();
                ItemStack itemStack2 = ((ItemStack)list.get((i + 1) % list.size()).getValidKeys().getFirst()).clone();
                Object object = List.of(Boolean.valueOf(false), Boolean.valueOf(true)).iterator();
                while (object.hasNext()) {
                    boolean bl = object.next();
                    fake = new Fake(bl);
                    fake.items[0] = itemStack2;
                    KeyCheckoutAudit.require(!abstractDungeon.checkKeys(fake.player, null), "Wrong key accepted");
                    fake.items[0] = itemStack.clone();
                    fake.items[0].setAmount(2);
                    KeyCheckoutAudit.require(abstractDungeon.checkKeys(fake.player, null) && abstractDungeon.checkKeys(fake.player, null) && fake.amount(0) == 2, "Checking charged a key");
                    abstractDungeon.consumeKeys(fake.player, null);
                    KeyCheckoutAudit.require(fake.amount(0) == 1, "First entry did not consume exactly one");
                    abstractDungeon.consumeKeys(fake.player, null);
                    KeyCheckoutAudit.require(fake.amount(0) == 0 && !abstractDungeon.checkKeys(fake.player, null), "Second entry did not consume last key");
                    n += 4;
                }
                object = new Fake(true);
                Fake fake2 = new Fake(false);
                ((Fake)object).items[40] = itemStack.clone();
                ((Fake)object).items[40].setAmount(3);
                fake2.items[0] = itemStack.clone();
                fake2.items[0].setAmount(4);
                fake = (IDungeonParty)Proxy.newProxyInstance(IDungeonParty.class.getClassLoader(), new Class[]{IDungeonParty.class}, (arg_0, arg_1, arg_2) -> KeyCheckoutAudit.lambda$run$0((Fake)object, fake2, arg_0, arg_1, arg_2));
                KeyCheckoutAudit.require(abstractDungeon.checkKeys((IDungeonParty)fake, null), "Party key check failed");
                abstractDungeon.consumeKeys((IDungeonParty)fake, null);
                KeyCheckoutAudit.require(((Fake)object).amount(40) == 2 && fake2.amount(0) == 4, "Party was over/undercharged");
                ++n;
            }
            commandSender.sendMessage("BMS KEY CHECKOUT AUDIT PASS: maps=9 checks=" + n + " normalAndAdmin=true copyReturningInventories=true checkDoesNotConsume=true onePerEntry=true lastKeyRemoved=true wrongKeyRejected=true offhand=true partyChargedOnce=true noRealPlayerItemsUsed=true");
        }
        catch (Throwable throwable) {
            commandSender.sendMessage("BMS KEY CHECKOUT AUDIT FAILED: " + String.valueOf(throwable));
            Bukkit.getLogger().log(Level.SEVERE, "BMS key checkout audit failed", throwable);
        }
    }

    private static /* synthetic */ Object lambda$run$0(Fake fake, Fake fake2, Object object, Method method, Object[] objectArray) throws Throwable {
        return switch (method.getName()) {
            case "getLeader" -> fake.player;
            case "getPlayers" -> List.of(fake.player, fake2.player);
            default -> throw new IllegalStateException("Unexpected party call " + method.getName());
        };
    }

    static final class Fake {
        final ItemStack[] items = new ItemStack[41];
        final Player player;

        Fake(boolean bl) {
            Player[] playerArray;
            PlayerInventory playerInventory = (PlayerInventory)Proxy.newProxyInstance(PlayerInventory.class.getClassLoader(), new Class[]{PlayerInventory.class}, (object, method, objectArray) -> switch (method.getName()) {
                case "getSize" -> Integer.valueOf(41);
                case "getItem" -> {
                    if (this.items[(Integer)objectArray[0]] == null) {
                        yield null;
                    }
                    yield this.items[(Integer)objectArray[0]].clone();
                }
                case "setItem" -> {
                    this.items[((Integer)objectArray[0]).intValue()] = objectArray[1] == null ? null : ((ItemStack)objectArray[1]).clone();
                    yield null;
                }
                case "getContents" -> (ItemStack)Arrays.stream(this.items).map(itemStack -> itemStack == null ? null : itemStack.clone()).toArray(ItemStack[]::new);
                default -> throw new IllegalStateException("Unexpected inventory call " + method.getName());
            });
            this.player = (Player)Proxy.newProxyInstance(Player.class.getClassLoader(), new Class[]{Player.class}, (object, method, objectArray) -> switch (method.getName()) {
                case "getInventory" -> playerInventory;
                case "isOp", "hasPermission" -> Boolean.valueOf(bl);
                case "getName" -> "BMS_Synthetic_Key_Test";
                case "getPlayer" -> playerArray[0];
                case "sendMessage" -> null;
                case "getUniqueId" -> UUID.fromString("c3acf66a-511b-4282-9206-0c0e06d0e313");
                default -> throw new IllegalStateException("Unexpected player call " + method.getName());
            });
            playerArray = new Player[]{this.player};
        }

        int amount(int n) {
            return this.items[n] == null ? 0 : this.items[n].getAmount();
        }
    }
}

