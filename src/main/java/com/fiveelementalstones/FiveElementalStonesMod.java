package com.fiveelementalstones;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class FiveElementalStonesMod implements ModInitializer {
    private int ticks;

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(this::tick);

        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
            Stones.isStone(player.getItemInHand(hand)) ? InteractionResult.FAIL : InteractionResult.PASS);

        // Les pierres gardées à la mort passent au nouveau joueur, dans le même slot.
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
            if (alive) return;
            Inventory old = oldPlayer.getInventory();
            for (int i = 0; i < old.getContainerSize(); i++) {
                if (Stones.isStone(old.getItem(i))) {
                    newPlayer.getInventory().setItem(i, old.getItem(i).copy());
                }
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) ->
            dispatcher.register(Commands.literal("stones")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("give")
                    .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("color", StringArgumentType.word())
                            .suggests((c, b) -> SharedSuggestionProvider.suggest(Stones.ALL.keySet(), b))
                            .executes(this::give))))));
    }

    private void tick(MinecraftServer server) {
        if (++ticks % 10 != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isDeadOrDying()) continue;
            Set<String> found = new HashSet<>();
            for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
                String id = Stones.id(stack);
                if (id != null) found.add(id);
            }
            for (String id : found) {
                Stones.Stone s = Stones.ALL.get(id);
                player.addEffect(new MobEffectInstance(s.effect(), 40, s.amplifier(), true, false, true));
            }

            // Color the player's name: purple when all five stones are owned,
            // otherwise use the first owned stone in the defined stone order.
            String nameColorStone = found.size() == Stones.ALL.size()
                ? "complete" : Stones.ALL.keySet().stream().filter(found::contains).findFirst().orElse(null);
            if (nameColorStone != null) {
                ChatFormatting color = nameColorStone.equals("complete")
                    ? ChatFormatting.LIGHT_PURPLE : Stones.ALL.get(nameColorStone).color();
                applyTeamColor(server.getScoreboard(), player.getScoreboardName(), "fes_name_" + nameColorStone, color);
            } else {
                PlayerTeam current = server.getScoreboard().getPlayersTeam(player.getScoreboardName());
                if (current != null && current.getName().startsWith("fes_name_")) {
                    server.getScoreboard().removePlayerFromTeam(player.getScoreboardName(), current);
                }
            }

            // Dropped stones receive a colored glowing outline matching the item.
            if (player.level() instanceof ServerLevel level) {
                for (ItemEntity itemEntity : level.getEntitiesOfClass(ItemEntity.class,
                        player.getBoundingBox().inflate(128.0))) {
                    String droppedId = Stones.id(itemEntity.getItem());
                    if (droppedId == null) continue;
                    Stones.Stone stone = Stones.ALL.get(droppedId);
                    itemEntity.setGlowingTag(true);
                    applyTeamColor(server.getScoreboard(), itemEntity.getScoreboardName(),
                        "fes_drop_" + droppedId, stone.color());
                }
            }
        }
    }

    private static void applyTeamColor(Scoreboard scoreboard, String scoreboardName,
            String teamName, ChatFormatting color) {
        PlayerTeam team = scoreboard.getPlayerTeam(teamName);
        if (team == null) team = scoreboard.addPlayerTeam(teamName);
        team.setColor(color);
        PlayerTeam current = scoreboard.getPlayersTeam(scoreboardName);
        if (current != team) {
            if (current != null) scoreboard.removePlayerFromTeam(scoreboardName, current);
            scoreboard.addPlayerToTeam(scoreboardName, team);
        }
    }

    private int give(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        String id = StringArgumentType.getString(context, "color").toLowerCase(java.util.Locale.ROOT);
        if (!Stones.ALL.containsKey(id)) {
            context.getSource().sendFailure(Component.literal("Unknown stone. Use red, yellow, green, blue, or black."));
            return 0;
        }
        ItemStack stack = Stones.make(id);
        if (!target.getInventory().add(stack)) target.drop(stack, false);
        context.getSource().sendSuccess(() -> Component.literal("Gave " + id + " stone to " + target.getName().getString() + "."), true);
        return 1;
    }
}
