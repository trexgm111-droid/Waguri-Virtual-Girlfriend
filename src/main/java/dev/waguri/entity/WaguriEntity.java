package dev.waguri.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.SitGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/** A lightweight, tameable Waguri companion with a saved affection meter. */
public class WaguriEntity extends TameableEntity {
    private int affection;
    private int heartCooldown;
    private int idleDialogueCooldown;

    public WaguriEntity(EntityType<? extends TameableEntity> type, World world) {
        super(type, world);
        setPersistent();
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return TameableEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 24.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.27)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 20.0);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new SitGoal(this));
        goalSelector.add(2, new FollowOwnerGoal(this, 1.05, 4.0F, 2.0F));
        goalSelector.add(3, new WanderAroundFarGoal(this, 0.75));
        goalSelector.add(4, new LookAtEntityGoal(this, PlayerEntity.class, 8.0F));
        goalSelector.add(5, new LookAroundGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient) return;
        if (heartCooldown > 0) heartCooldown--;
        if (idleDialogueCooldown > 0) idleDialogueCooldown--;

        LivingEntity owner = getOwner();
        if (isTamed() && owner != null && owner.isAlive()
                && squaredDistanceTo(owner) < 16.0 && heartCooldown == 0) {
            if (getWorld() instanceof ServerWorld serverWorld) {
                serverWorld.spawnParticles(ParticleTypes.HEART,
                    getX(), getY() + getHeight() + 0.15, getZ(), 1,
                    0.22, 0.12, 0.22, 0.0);
            }
            heartCooldown = 100;
        }
    }

    @Override
    public ActionResult interactMob(PlayerEntity player, Hand hand) {
        ItemStack held = player.getStackInHand(hand);
        if (getWorld().isClient) return ActionResult.SUCCESS;

        if (!isTamed() && isFlowerGift(held)) {
            if (!player.getAbilities().creativeMode) held.decrement(1);
            setOwner(player);
            setTamed(true, true);
            setSitting(false);
            affection = 20;
            setCustomName(Text.literal("Waguri"));
            player.sendMessage(Text.literal("§dWaguri: Senang bertemu denganmu! Mulai sekarang, ayo bertualang bersama. ♡"), true);
            return ActionResult.SUCCESS;
        }

        if (isTamed() && isOwner(player)) {
            if (player.isSneaking()) {
                setSitting(!isSitting());
                player.sendMessage(Text.literal(isSitting()
                    ? "§dWaguri duduk dengan manis sambil menunggumu. ♡"
                    : "§dWaguri: Yeay, ayo jalan-jalan!"), true);
            } else if (isFlowerGift(held)) {
                if (!player.getAbilities().creativeMode) held.decrement(1);
                affection = Math.min(100, affection + 10);
                heal(2.0F);
                player.sendMessage(Text.literal("§dWaguri menerima bunga dengan senang hati! Kedekatan: " + affection + "% ♡"), true);
            } else {
                affection = Math.min(100, affection + 1);
                player.sendMessage(Text.literal("§dWaguri: " + getDialogue() + " §7[Kedekatan " + affection + "%]"), true);
            }
            return ActionResult.SUCCESS;
        }
        return ActionResult.PASS;
    }

    private String getDialogue() {
        String[] warm = {
            "Hari ini menyenangkan karena kita bersama! ♡",
            "Jangan lupa istirahat juga, ya?",
            "Aku akan menemanimu ke mana pun.",
            "Lihat, langitnya cantik sekali hari ini!",
            "Terima kasih sudah mengajakku bertualang. ♡"
        };
        String[] close = {
            "Aku paling suka menghabiskan waktu denganmu! ♡",
            "Kalau bersamamu, aku merasa tenang.",
            "Boleh kita terus bersama seperti ini?",
            "Kamu selalu membuat hariku lebih cerah! ♡",
            "Aku senang sekali menjadi teman petualanganmu."
        };
        String[] lines = affection >= 70 ? close : warm;
        return lines[random.nextInt(lines.length)];
    }

    private boolean isFlowerGift(ItemStack stack) {
        return stack.isOf(Items.POPPY) || stack.isOf(Items.DANDELION)
            || stack.isOf(Items.SUNFLOWER) || stack.isOf(Items.PINK_TULIP)
            || stack.isOf(Items.AZURE_BLUET) || stack.isOf(Items.LILAC)
            || stack.isOf(Items.PEONY) || stack.isOf(Items.ROSE_BUSH)
            || stack.isOf(Items.CORNFLOWER) || stack.isOf(Items.ORANGE_TULIP)
            || stack.isOf(Items.WHITE_TULIP) || stack.isOf(Items.RED_TULIP);
    }

    public int getAffection() { return affection; }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt("WaguriAffection", affection);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        affection = Math.max(0, Math.min(100, nbt.getInt("WaguriAffection")));
    }
@Override
public boolean isBreedingItem(ItemStack stack) {
    return isFlowerGift(stack);
}
@Override
public PassiveEntity createChild(
        ServerWorld world,
        PassiveEntity mate
) {
    return new WaguriEntity(
        (EntityType<? extends TameableEntity>) this.getType(),
        world
    );
}



