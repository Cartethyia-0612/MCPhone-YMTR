package dev.ymtrphone.server;

import dev.ymtrphone.core.BalanceMath;
import dev.ymtrphone.core.TopupPackages;
import mtr.data.TicketSystem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.OptionalInt;

/** The only code that touches YMTR's ticket balance. Runs on the server thread. */
public final class YmtrBalanceBridge {
    public record Topup(int balance, int spent) {}

    private YmtrBalanceBridge() {}

    public static int read(ServerPlayer player) {
        TicketSystem.addObjectivesIfMissing(player.level());
        return TicketSystem.getPlayerScore(player.level(), player, TicketSystem.BALANCE_OBJECTIVE).getScore();
    }

    public static Result topup(ServerPlayer player, TopupPackages.TopupPackage pack) {
        TicketSystem.addObjectivesIfMissing(player.level());
        var score = TicketSystem.getPlayerScore(player.level(), player, TicketSystem.BALANCE_OBJECTIVE);
        int current = score.getScore();
        OptionalInt target = BalanceMath.add(current, pack.credit());
        if (target.isEmpty()) {
            return Result.of(PhoneResult.BALANCE_LIMIT, current);
        }
        int available = player.getInventory().countItem(Items.EMERALD);
        if (available < pack.emeralds()) {
            return Result.of(PhoneResult.INSUFFICIENT_EMERALDS, current);
        }
        score.setScore(target.getAsInt());
        int removed = ContainerHelper.clearOrCountMatchingItems(player.getInventory(),
                stack -> stack.is(Items.EMERALD), pack.emeralds(), false);
        if (removed != pack.emeralds()) {
            // The count was taken on the same server thread immediately before this, so this is
            // only a last line of defence. Never keep credit whose emeralds were not removed.
            score.setScore(current);
            return Result.of(PhoneResult.INSUFFICIENT_EMERALDS, current);
        }
        return new Result(PhoneResult.OK, target.getAsInt(), pack.emeralds());
    }

    public enum PhoneResult {
        OK, UNAVAILABLE, INVALID_PACKAGE, INSUFFICIENT_EMERALDS, BALANCE_LIMIT
    }

    public record Result(PhoneResult result, int balance, int spent) {
        static Result of(PhoneResult result, int balance) {
            return new Result(result, balance, 0);
        }
    }
}
