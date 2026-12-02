package com.bytecompanion.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.*;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import java.util.ArrayList;
import java.util.List;

/** A first Fabric port of BYTE. Further AI systems can be layered onto this class. */
public class ByteEntity extends PathAwareEntity {
    public enum CommandMode { FOLLOW, STAY, GUARD, MINING }
    private CommandMode commandMode = CommandMode.FOLLOW;
    private final List<ItemStack> byteInventory = new ArrayList<>(9);
    private int miningCooldown;
    private int pickupCooldown;

    public ByteEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
        setPersistent();
        for (int i = 0; i < 9; i++) byteInventory.add(ItemStack.EMPTY);
        setCustomName(Text.literal("Чепушило"));
        setCustomNameVisible(true);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return PathAwareEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, 40.0)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.30)
                .add(EntityAttributes.ATTACK_DAMAGE, 5.0)
                .add(EntityAttributes.FOLLOW_RANGE, 32.0)
                .add(EntityAttributes.ARMOR, 6.0);
    }

    @Override protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.add(2, new FollowPlayerGoal(this));
        goalSelector.add(3, new WanderAroundFarGoal(this, 0.85));
        goalSelector.add(4, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
        goalSelector.add(5, new LookAroundGoal(this));
        targetSelector.add(1, new RevengeGoal(this));
    }

    public CommandMode getCommandMode() { return commandMode; }
    public void setCommandMode(CommandMode mode) { commandMode = mode; getNavigation().stop(); }

    @Override public void tick() {
        super.tick();
        if (getWorld().isClient) return;
        if (pickupCooldown > 0) pickupCooldown--;
        if (miningCooldown > 0) miningCooldown--;
        if (pickupCooldown == 0) { collectItems(); pickupCooldown = 10; }
        if (commandMode == CommandMode.MINING && miningCooldown == 0) mineNearbyBlock();
        if (commandMode == CommandMode.STAY) getNavigation().stop();
        if (commandMode == CommandMode.GUARD && getTarget() == null) {
            PlayerEntity owner = getWorld().getClosestPlayer(this, 10.0);
            if (owner != null && owner.getAttacker() != null && owner.getAttacker().isAlive()) setTarget(owner.getAttacker());
        }
    }

    private void collectItems() {
        for (ItemEntity item : getWorld().getEntitiesByClass(ItemEntity.class, getBoundingBox().expand(2.5), e -> true)) {
            ItemStack stack = item.getStack().copy();
            for (int i = 0; i < byteInventory.size() && !stack.isEmpty(); i++) {
                ItemStack slot = byteInventory.get(i);
                if (slot.isEmpty()) { byteInventory.set(i, stack.copy()); stack.setCount(0); }
                else if (ItemStack.areItemsAndComponentsEqual(slot, stack) && slot.getCount() < slot.getMaxCount()) {
                    int n = Math.min(stack.getCount(), slot.getMaxCount() - slot.getCount());
                    slot.increment(n); stack.decrement(n);
                }
            }
            if (stack.isEmpty()) item.discard(); else item.setStack(stack);
        }
    }

    private void mineNearbyBlock() {
        if (!(getWorld() instanceof ServerWorld world)) return;
        ItemStack tool = getEquippedStack(EquipmentSlot.MAINHAND);
        if (!(tool.getItem() instanceof PickaxeItem)) { miningCooldown = 40; return; }
        BlockPos origin = getBlockPos();
        BlockPos target = null;
        double best = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.iterate(origin.add(-5,-2,-5), origin.add(5,2,5))) {
            BlockState state = world.getBlockState(pos);
            if (!(state.isOf(Blocks.STONE) || state.isOf(Blocks.DEEPSLATE) || state.isIn(BlockTags.COAL_ORES)
                    || state.isIn(BlockTags.IRON_ORES) || state.isIn(BlockTags.COPPER_ORES) || state.isIn(BlockTags.GOLD_ORES)
                    || state.isIn(BlockTags.REDSTONE_ORES) || state.isIn(BlockTags.LAPIS_ORES) || state.isIn(BlockTags.DIAMOND_ORES))) continue;
            double d = pos.getSquaredDistance(getPos());
            if (d < best) { best = d; target = pos.toImmutable(); }
        }
        if (target == null) { miningCooldown = 40; return; }
        if (best > 5.0) { getNavigation().startMovingTo(target.getX()+0.5, target.getY(), target.getZ()+0.5, 1.0); miningCooldown = 20; }
        else { world.breakBlock(target, true, this); miningCooldown = 20; }
    }

    public String getInventorySummary() {
        StringBuilder out = new StringBuilder("Инвентарь Чепушилы: ");
        boolean any = false;
        for (int i = 0; i < byteInventory.size(); i++) {
            ItemStack stack = byteInventory.get(i);
            if (!stack.isEmpty()) { if (any) out.append(", "); out.append(stack.getName().getString()).append(" x").append(stack.getCount()); any = true; }
        }
        return any ? out.toString() : "Инвентарь Чепушилы пуст.";
    }

    @Override public ActionResult interactMob(PlayerEntity player, Hand hand) {
        ItemStack held = player.getStackInHand(hand);
        if (!getWorld().isClient && held.getItem() instanceof ArmorItem armor) {
            EquipmentSlot slot = armor.getSlotType();
            ItemStack old = getEquippedStack(slot);
            if (old.isEmpty() || armor.getProtection() > ((old.getItem() instanceof ArmorItem a) ? a.getProtection() : -1)) {
                equipStack(slot, held.copyWithCount(1));
                if (!player.getAbilities().creativeMode) held.decrement(1);
                if (!old.isEmpty()) dropStack(old);
                player.sendMessage(Text.literal("Чепушило надел броню!"), false);
                return ActionResult.SUCCESS;
            }
        }
        if (!getWorld().isClient && !held.isEmpty() && held.getItem().isFood()) {
            heal(8.0f); if (!player.getAbilities().creativeMode) held.decrement(1);
            player.sendMessage(Text.literal("Чепушило благодарно съел угощение."), false);
            return ActionResult.SUCCESS;
        }
        return super.interactMob(player, hand);
    }

    @Override public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putString("CommandMode", commandMode.name());
        for (int i = 0; i < byteInventory.size(); i++) nbt.put("ByteSlot" + i, byteInventory.get(i).encode(getRegistryManager()));
    }

    @Override public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        try { commandMode = CommandMode.valueOf(nbt.getString("CommandMode")); } catch (Exception ignored) { commandMode = CommandMode.FOLLOW; }
        for (int i = 0; i < byteInventory.size(); i++) {
            String key = "ByteSlot" + i;
            if (nbt.contains(key)) byteInventory.set(i, ItemStack.fromNbt(getRegistryManager(), nbt.get(key)).orElse(ItemStack.EMPTY));
        }
    }

    private static class FollowPlayerGoal extends Goal {
        private final ByteEntity mob;
        private PlayerEntity player;
        FollowPlayerGoal(ByteEntity mob) { this.mob = mob; setControls(java.util.EnumSet.of(Control.MOVE, Control.LOOK)); }
        @Override public boolean canStart() {
            if (mob.commandMode != CommandMode.FOLLOW) return false;
            player = mob.getWorld().getClosestPlayer(mob, 32.0);
            return player != null && mob.squaredDistanceTo(player) > 9.0;
        }
        @Override public boolean shouldContinue() { return mob.commandMode == CommandMode.FOLLOW && player != null && player.isAlive() && mob.squaredDistanceTo(player) > 6.25; }
        @Override public void tick() { if (player != null) { mob.getLookControl().lookAt(player, 30, 30); mob.getNavigation().startMovingTo(player, 1.15); } }
        @Override public void stop() { player = null; mob.getNavigation().stop(); }
    }
}
