package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.EnergySpherePayload;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * The bosses' deaths: instead of the vanilla flip, each boss staggers, collapses forward and sinks over three seconds
 * (the collapse is applied by the renderer, the limp pose by BossDeathAnimation) while its own element pours out of it,
 * ending in a burst and a sphere of its colour. Vanilla deathTime is never advanced, so no flip and no red tint.
 */
public final class BossDeath {
    public static final int TICKS = 60;
    static final String KEY = "UcdmDying";
    private BossDeath() { }

    public enum Style {
        SAURON(0xFF6020), ZASWORDER(0xFFFFFF), GAIA(0x60E060), MONOCHROMATIC(0xFFF6D8), PENASYD(0xFFD24A), KAKAREKO(0x900010),
        VANKYU(0x64DCFF), MOTHOK(0xA01818), LUSHFIEND(0x6EC86E), ELECTRONITE(0xC88CFF), SCATHRAX(0x6A0010), NEXUS_DRAKE(0x9B4DFF), DRYOSKEL(0x5BD12E), KING_LURKER(0xFF8A1C), XALTHURION(0xFFC81E), LORD_GOLEM(0x3CF0FF), SAUROPHAGANAX(0xFF6A1C), PYROTITAN(0xFF7A1C), AEROCOLOSSUS(0xB48CFF), ROCKET_TYRANT(0x8A3CE0), SAGEKI(0x8A0012);
        final int color;
        Style(int color) { this.color = color; }
    }
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.6F, 0.05F, 0.05F), 2F),
            GOLD = new DustParticleOptions(new Vector3f(1F, 0.82F, 0.25F), 2F), VIOLET = new DustParticleOptions(new Vector3f(0.6F, 0.3F, 1F), 2F),
            RED_EYE = new DustParticleOptions(new Vector3f(0.9F, 0.05F, 0.05F), 1.5F), GREEN = new DustParticleOptions(new Vector3f(0.3F, 0.85F, 0.25F), 2F);

    /** Ticks into the death (both sides count on their own). */
    public static int ticks(Entity boss) { return boss.getPersistentData().getInt(KEY); }
    /** 0..1 through the death, smooth on the client. */
    public static float progress(Entity boss, float partial) { return progress(boss, partial, TICKS); }
    public static float progress(Entity boss, float partial, int length) { return Mth.clamp((ticks(boss) + partial) / length, 0, 1); }

    public static void tick(LivingEntity boss, Style style, AnimationState animation) { tick(boss, style, animation, TICKS); }
    /** For the ones that take their time to die. */
    public static void tick(LivingEntity boss, Style style, AnimationState animation, int length) {
        int t = ticks(boss) + 1;
        boss.getPersistentData().putInt(KEY, t);
        if (boss.level().isClientSide) { animation.startIfStopped(boss.tickCount); return; }
        ServerLevel server = (ServerLevel) boss.level();
        double h = boss.getBbHeight(), w = boss.getBbWidth();
        Vec3 core = boss.position().add(0, h * 0.5, 0);
        int amount = 2 + t * TICKS / length / 6;   // the bleeding of its element grows as it dies
        if (style == Style.ROCKET_TYRANT) {   // the souls he held leave him, few enough to see him go
            if (t % 2 == 0) server.sendParticles(ParticleTypes.SOUL, core.x, core.y, core.z, 1 + t / 25, 0.5, 0.5, 0.5, 0.05);
            server.sendParticles(ParticleTypes.REVERSE_PORTAL, core.x, boss.getY() + 0.2, core.z, 2, 0.7, 0.1, 0.7, 0.03);
        } else for (ParticleOptions particle : particles(style, server, boss))
            server.sendParticles(particle, core.x, core.y, core.z, amount, w * 0.45, h * 0.35, w * 0.45, 0.04);
        if (t == 2) boss.playSound(SoundEvents.WARDEN_HEARTBEAT, 3, 0.5F);
        if (t >= length - 1) finish(boss, style, server, core);
    }
    private static ParticleOptions[] particles(Style style, ServerLevel server, LivingEntity boss) {
        return switch (style) {
            case SAURON -> new ParticleOptions[]{ParticleTypes.FLAME, ParticleTypes.LAVA, ParticleTypes.LARGE_SMOKE};
            case ZASWORDER -> new ParticleOptions[]{new BlockParticleOption(ParticleTypes.BLOCK, UCDM.RUSTED_METAL.get().defaultBlockState()), ParticleTypes.ASH, ParticleTypes.SMOKE};
            case GAIA -> new ParticleOptions[]{ParticleTypes.CHERRY_LEAVES, ParticleTypes.HAPPY_VILLAGER, ParticleTypes.COMPOSTER};
            case MONOCHROMATIC -> new ParticleOptions[]{ParticleTypes.END_ROD, ParticleTypes.FIREWORK, new DustParticleOptions(new Vector3f(boss.getRandom().nextFloat(), boss.getRandom().nextFloat(), 1), 2F)};
            case PENASYD -> new ParticleOptions[]{GOLD, new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.GOLD_NUGGET)), ParticleTypes.WAX_ON};
            case KAKAREKO -> new ParticleOptions[]{ParticleTypes.SQUID_INK, RED_EYE, ParticleTypes.SCULK_SOUL};
            case VANKYU -> new ParticleOptions[]{ParticleTypes.SNOWFLAKE, ParticleTypes.SOUL_FIRE_FLAME, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState())};
            case MOTHOK -> new ParticleOptions[]{BLOOD, new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.BONE)), ParticleTypes.DAMAGE_INDICATOR};
            case LUSHFIEND -> new ParticleOptions[]{ParticleTypes.SPORE_BLOSSOM_AIR, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSS_BLOCK.defaultBlockState()), GREEN};
            case ELECTRONITE -> new ParticleOptions[]{ParticleTypes.ELECTRIC_SPARK, ParticleTypes.LARGE_SMOKE, ParticleTypes.FLAME};
            case SCATHRAX -> new ParticleOptions[]{BloodPoolEntity.BLACK_BLOOD, ParticleTypes.DRIPPING_OBSIDIAN_TEAR, BLOOD};
            case NEXUS_DRAKE -> new ParticleOptions[]{ParticleTypes.PORTAL, ParticleTypes.END_ROD, VIOLET, ParticleTypes.ELECTRIC_SPARK};
            case DRYOSKEL -> new ParticleOptions[]{ParticleTypes.SPORE_BLOSSOM_AIR, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), GREEN, ParticleTypes.COMPOSTER};
            case KING_LURKER -> new ParticleOptions[]{KingLurkerRules.ORANGE, VIOLET, ParticleTypes.WAX_ON, ParticleTypes.REVERSE_PORTAL};
            case XALTHURION -> new ParticleOptions[]{XalthurionRules.YELLOW, XalthurionRules.BLACK, ParticleTypes.LARGE_SMOKE, ParticleTypes.SOUL};
            case LORD_GOLEM -> new ParticleOptions[]{LordGolemEntity.CYAN_DUST, LordGolemEntity.BLACK_DUST, ParticleTypes.ELECTRIC_SPARK, ParticleTypes.LARGE_SMOKE};
            case SAUROPHAGANAX -> new ParticleOptions[]{ParticleTypes.FLAME, ParticleTypes.LAVA, SaurophaganaxEntity.ASH, ParticleTypes.LARGE_SMOKE};
            case ROCKET_TYRANT -> new ParticleOptions[]{ParticleTypes.SOUL, ParticleTypes.SQUID_INK, ParticleTypes.REVERSE_PORTAL, ParticleTypes.LARGE_SMOKE};
            case AEROCOLOSSUS -> new ParticleOptions[]{ParticleTypes.CLOUD, ParticleTypes.END_ROD, AerocolossusEntity.VIOLET, ParticleTypes.SOUL_FIRE_FLAME};
            case SAGEKI -> new ParticleOptions[]{BloodPoolEntity.BLACK_BLOOD, BLOOD, SagekiEntity.BONE, new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.BONE))};
            case PYROTITAN -> new ParticleOptions[]{ParticleTypes.FLAME, ParticleTypes.LAVA, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.LARGE_SMOKE,
                    PyrotitanEntity.DUST[PyrotitanEntity.BLACK]};
        };
    }
    /** The last breath: a burst of its element, a flash and an expanding sphere of its colour, then it is gone. */
    private static void finish(LivingEntity boss, Style style, ServerLevel server, Vec3 core) {
        double h = boss.getBbHeight(), w = boss.getBbWidth();
        for (ParticleOptions particle : particles(style, server, boss)) {
            for (int i = 0; i < 40; i++) {
                Vec3 dir = new Vec3(boss.getRandom().nextGaussian(), boss.getRandom().nextGaussian() * 0.7 + 0.2, boss.getRandom().nextGaussian()).normalize();
                server.sendParticles(particle, core.x, core.y, core.z, 0, dir.x, dir.y, dir.z, 0.5 + boss.getRandom().nextDouble() * 0.6);
            }
        }
        server.sendParticles(ParticleTypes.FLASH, core.x, core.y, core.z, 1, 0, 0, 0, 0);
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, core.x, core.y, core.z, 1, 0, 0, 0, 0);
        PacketDistributor.sendToPlayersNear(server, null, core.x, core.y, core.z, 160, new EnergySpherePayload(core, (float) Math.max(6, h * 1.4), style.color, 18));
        boss.playSound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.6F);
        switch (style) {   // a few deaths leave a mark on the world
            case GAIA, LUSHFIEND, DRYOSKEL -> NatureGrowth.grow(server, boss.blockPosition(), 6, 40, true);   // the jungle grows back where it fell
            case SCATHRAX, SAGEKI -> {
                var pool = UCDM.BLOOD_POOL.get().create(server);
                if (pool != null) { pool.setup(Direction.UP, (float) (w * 1.2 + 1.5), 400, false, null); pool.moveTo(boss.getX(), boss.getY() + 0.05, boss.getZ()); server.addFreshEntity(pool); }
            }
            case ZASWORDER -> PacketDistributor.sendToPlayersNear(server, null, core.x, core.y, core.z, 128,
                    new net.megonha.ucdm.network.SlashVisualPayload(boss.position().add(0, 1, 0), new Vec3(1, 0, 0), 12, 2, false, true, net.megonha.ucdm.network.SlashVisualPayload.VOID));
            default -> { }
        }
        server.broadcastEntityEvent(boss, (byte) 60);
        boss.remove(Entity.RemovalReason.KILLED);
    }
}
