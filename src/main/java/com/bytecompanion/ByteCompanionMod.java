package com.bytecompanion;

import com.bytecompanion.entity.ByteEntity;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.server.command.CommandManager;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import java.util.Comparator;

public class ByteCompanionMod implements ModInitializer {
    public static final String MOD_ID = "bytecompanion";
    public static final Identifier BYTE_ID = Identifier.of(MOD_ID, "byte");
    public static final EntityType<ByteEntity> BYTE = Registry.register(
            Registries.ENTITY_TYPE, BYTE_ID,
            EntityType.Builder.create(ByteEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.6f, 1.8f).maxTrackingRange(10).build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, BYTE_ID))
    );
    public static final Item BYTE_SPAWN_EGG = Registry.register(
            Registries.ITEM, Identifier.of(MOD_ID, "byte_spawn_egg"),
            new SpawnEggItem(BYTE, 0x168DCE, 0xFFFFFF, new Item.Settings())
    );

    @Override public void onInitialize() {
        FabricDefaultAttributeRegistry.register(BYTE, ByteEntity.createAttributes());
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(entries -> entries.add(BYTE_SPAWN_EGG));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity player = handler.player;
            if (player.getCommandTags().contains("bytecompanion_auto_spawned")) return;
            server.execute(() -> tryAutoSpawn(player));
        });
        registerCommands();
    }

    private static void tryAutoSpawn(ServerPlayerEntity player) {
        if (!player.isAlive() || player.getCommandTags().contains("bytecompanion_auto_spawned")) return;
        ServerWorld world = player.getServerWorld();
        int[][] offsets = {{3,0},{-3,0},{0,3},{0,-3},{4,2},{-4,-2}};
        for (int[] offset : offsets) {
            BlockPos probe = player.getBlockPos().add(offset[0], 0, offset[1]);
            BlockPos surface = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING, probe);
            ByteEntity byteEntity = BYTE.create(world);
            if (byteEntity == null) return;
            byteEntity.refreshPositionAndAngles(surface.getX()+0.5, surface.getY(), surface.getZ()+0.5, player.getYaw(), 0);
            if (world.isSpaceEmpty(byteEntity) && world.spawnEntity(byteEntity)) {
                player.addCommandTag("bytecompanion_auto_spawned");
                player.sendMessage(Text.literal("§bЧепушило§f появился рядом! Поздоровайся с ним."), false);
                return;
            }
            byteEntity.discard();
        }
    }

    private static void registerCommands() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
                CommandManager.literal("byte")
                        .then(CommandManager.literal("follow").executes(ctx -> setMode(ctx.getSource().getPlayerOrThrow(), ByteEntity.CommandMode.FOLLOW, "Чепушило следует за тобой.")))
                        .then(CommandManager.literal("stay").executes(ctx -> setMode(ctx.getSource().getPlayerOrThrow(), ByteEntity.CommandMode.STAY, "Чепушило остаётся на месте.")))
                        .then(CommandManager.literal("guard").executes(ctx -> setMode(ctx.getSource().getPlayerOrThrow(), ByteEntity.CommandMode.GUARD, "Чепушило охраняет тебя.")))
                        .then(CommandManager.literal("mine").executes(ctx -> setMode(ctx.getSource().getPlayerOrThrow(), ByteEntity.CommandMode.MINING, "Чепушило ищет руды. Дай ему кирку!")))
                        .then(CommandManager.literal("inventory").executes(ctx -> showInventory(ctx.getSource().getPlayerOrThrow())))
        ));
    }
    private static int setMode(ServerPlayerEntity player, ByteEntity.CommandMode mode, String message) {
        ByteEntity companion = nearest(player);
        if (companion == null) { player.sendMessage(Text.literal("Рядом нет Чепушилы."), false); return 0; }
        companion.setCommandMode(mode); player.sendMessage(Text.literal(message), false); return 1;
    }
    private static int showInventory(ServerPlayerEntity player) {
        ByteEntity companion = nearest(player);
        if (companion == null) { player.sendMessage(Text.literal("Рядом нет Чепушилы."), false); return 0; }
        player.sendMessage(Text.literal(companion.getInventorySummary()), false); return 1;
    }
    private static ByteEntity nearest(PlayerEntity player) {
        return player.getWorld().getEntitiesByClass(ByteEntity.class, player.getBoundingBox().expand(24), e -> true)
                .stream().min(Comparator.comparingDouble(e -> e.squaredDistanceTo(player))).orElse(null);
    }
}
