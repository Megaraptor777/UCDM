package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.network.DreadLookPayload;
import net.megonha.ucdm.network.SlashVisualPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public class ZasworderEntity extends Monster {
    /** Death: staggers, collapses and sinks while its element pours out (see BossDeath). */
    public final net.minecraft.world.entity.AnimationState deathAnimation = new net.minecraft.world.entity.AnimationState();
    @Override protected void tickDeath() { BossDeath.tick(this, BossDeath.Style.ZASWORDER, deathAnimation); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return net.megonha.ucdm.UCDM.ZASWORDER_DEATH.get(); }
    private static final EntityDataAccessor<Integer> CAST = SynchedEntityData.defineId(ZasworderEntity.class, EntityDataSerializers.INT);
    static final int TELEPORT = 1, SLASH = 2, DREAD = 3, JUMP = 4, PRIMORDIAL = 5;
    /** Summoning: risen slowly out of a dark portal in the ground over EMERGE_TICKS (not a regular, cooled-down ability). */
    static final int EMERGE = 6, EMERGE_TICKS = 80;
    // Destructive reach of the Rust Slash and of each Super Jump slash; the blade cuts BLADE_HALF_WIDTH to each side
    // and CUT_HALF_THICKNESS above/below its plane.
    static final int SLASH_REACH = 28, JUMP_SLASH_REACH = 14;
    static final double BLADE_HALF_WIDTH = 4, CUT_HALF_THICKNESS = 1;
    public final AnimationState idleAnimation = new AnimationState();
    public final AnimationState attackAnimation = new AnimationState();
    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_20);
    private final int[] cooldowns = new int[6];
    private final ArrayDeque<BlockPos> cutBlocks = new ArrayDeque<>(), rustDeposits = new ArrayDeque<>();
    private final Map<BlockPos, BlockState> portalBlocks = new HashMap<>();
    private int castTicks, globalCooldown = 60, meleeAnimationTicks, flightTicks;
    private Vec3 portalStart, portalDestination, jumpStart, jumpDestination;
    private boolean movementWasNoGravity;
    private double jumpHeight;
    private final BossPursuitActivity pursuitActivity = new BossPursuitActivity();

    public ZasworderEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 750;
        setPersistenceRequired();
        Config.initialize(this);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 2000)
                .add(Attributes.ATTACK_DAMAGE, 180).add(Attributes.ARMOR, 16)
                .add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, 512).add(Attributes.STEP_HEIGHT, 2);
    }

    @Override protected PathNavigation createNavigation(Level level) { return new BossGroundNavigation(this, level); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CAST, 0);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LongRangeMeleeAttackGoal(this, 1, () -> entityData.get(CAST) == 0) {
            @Override protected boolean canPerformAttack(LivingEntity target) {
                return isTimeToAttack() && getBoundingBox().inflate(3).intersects(target.getBoundingBox())
                        && distanceToSqr(target) <= Math.pow(3 + getBbWidth() / 2 + target.getBbWidth() / 2, 2)
                        && getSensing().hasLineOfSight(target);
            }
        });
    }

    @Override public boolean doHurtTarget(Entity target) {
        level().broadcastEntityEvent(this, (byte) 4);
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity victim) PrimordialOxidation.armor(victim);
        return hit;
    }

    @Override public void handleEntityEvent(byte id) {
        if (id == 4) { attackAnimation.start(tickCount); meleeAnimationTicks = 20; }
        else super.handleEntityEvent(id);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            idleAnimation.animateWhen((entityData.get(CAST) == 0 && !walkAnimation.isMoving()) || isEmerging(), tickCount);
            if (isEmerging()) emergeParticles();
            else if (entityData.get(CAST) != 0) attackAnimation.startIfStopped(tickCount);
            else if (--meleeAnimationTicks <= 0) attackAnimation.stop();
            return;
        }
        if (!isAlive()) { pursuitActivity.clear(); finishMovement(); return; }
        ServerLevel server = (ServerLevel) level();
        bossBar.setName(getDisplayName());
        bossBar.setProgress(getHealth() / getMaxHealth());
        BossTargeting.validateCurrent(this);
        if (tickCount % 20 == 0) { heal(Config.ZASWORDER.regeneration()); BossTargeting.acquire(this, server); }
        if (Config.ZASWORDER.passive("oxidation") && tickCount % 5 == 0) PrimordialOxidation.touchingItems(this);
        processCuts(server);
        for (int i = 1; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (globalCooldown > 0) globalCooldown--;
        LivingEntity target = getTarget();
        pursuitActivity.update(this, target);
        if (entityData.get(CAST) != 0) {
            getNavigation().stop();
            if (target != null) getLookControl().setLookAt(target, 30, 30);
            tickCast(server, target);
        } else if (!isNoAi() && target != null && BossTargeting.validVictim(this, target) && tickCount % 10 == 0 && globalCooldown == 0) {
            chooseAbility(target);
        }
    }

    private void chooseAbility(LivingEntity target) {
        double distance = distanceTo(target);
        if ((distance > 24 || !hasLineOfSight(target) || Math.abs(target.getY() - getY()) > 5) && ready(TELEPORT) && random.nextFloat() < 0.65F)
            begin(TELEPORT, 160);
        else if (distance <= 50 && ready(PRIMORDIAL) && random.nextFloat() < 0.12F) begin(PRIMORDIAL, 600);
        else if (distance <= 60 && ready(DREAD) && random.nextFloat() < 0.2F) begin(DREAD, 300);
        else if (distance > 6 && distance <= 96 && ready(JUMP) && random.nextFloat() < 0.3F) begin(JUMP, 200);
        else if (distance <= 24 && ready(SLASH) && random.nextFloat() < 0.45F) begin(SLASH, 100);
    }

    private boolean ready(int ability) { return cooldowns[ability] == 0; }
    void begin(int ability, int cooldown) {
        entityData.set(CAST, ability);
        castTicks = 0;
        cooldowns[ability] = cooldown;
        getNavigation().stop();
        playSound(SoundEvents.WITHER_AMBIENT, 2, 0.65F);
        if (ability == SLASH || ability == JUMP || ability == PRIMORDIAL) playSound(UCDM.ZASWORDER_BLADE_DRAW.get(), 2, ability == PRIMORDIAL ? 0.6F : 0.8F);
    }

    /** Layered release of a cut: sword sweep, air whoosh and a short metallic ring. Played once per release, not per slash. */
    private void bladeSound(float volume, float pitch) {
        playSound(UCDM.ZASWORDER_SLASH.get(), volume, pitch);
        playSound(UCDM.ZASWORDER_SLASH_WHOOSH.get(), volume, pitch);
        playSound(UCDM.ZASWORDER_BLADE_RING.get(), volume * 0.6F, pitch);
    }

    private void tickCast(ServerLevel server, LivingEntity target) {
        castTicks++;
        int ability = entityData.get(CAST);
        if (ability == TELEPORT && portalStart != null) { tickPortal(); return; }
        if (ability == EMERGE) { tickEmerge(server); return; }
        if (ability == JUMP && jumpStart != null) { tickJump(server); return; }
        if (target == null || !target.isAlive()) { endCast(); return; }
        server.sendParticles(ParticleTypes.CRIT, getX(), getY() + 4, getZ(), 5, 1, 1, 1, 0.03);
        switch (ability) {
            case TELEPORT -> { if (castTicks == 1) startPortal(server, target); }
            case SLASH -> { if (castTicks == 20) {
                boolean vertical = random.nextBoolean();
                slash(server, position().add(0, 3, 0), target.getEyePosition().subtract(position().add(0, 3, 0)).normalize(), SLASH_REACH, Config.ZASWORDER.skill("rust_slash"), vertical, true);
                bladeSound(3, vertical ? 0.85F : 1F);
            } }
            case DREAD -> { if (castTicks == 20) dread(server); }
            case JUMP -> { if (castTicks == 20) launchJump(target); }
            case PRIMORDIAL -> { if (castTicks == 60) primordial(server); }
        }
        if (castTicks >= (ability == PRIMORDIAL ? 70 : 35)) endCast();
    }

    private void endCast() { entityData.set(CAST, 0); globalCooldown = 30; }

    private void startPortal(ServerLevel server, LivingEntity target) {
        Vec3 facing = target.getLookAngle().multiply(1, 0, 1).normalize();
        if (facing.lengthSqr() < 0.1) facing = new Vec3(0, 0, 1);
        int side = random.nextBoolean() ? 1 : -1;
        Vec3 destination = BossMovement.nearbyLanding(server, this, target.position().add(facing.scale(6 * side)));
        if (destination == null) destination = BossMovement.nearbyLanding(server, this, target.position().add(facing.scale(-6 * side)));
        if (destination == null) { endCast(); return; }
        portalStart = position();
        portalDestination = destination;
        movementWasNoGravity = isNoGravity();
        noPhysics = true;
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        portalFloor(server, BlockPos.containing(portalStart).below());
        portalFloor(server, BlockPos.containing(portalDestination).below());
        playSound(SoundEvents.ENDERMAN_TELEPORT, 2, 0.55F);
    }

    private void portalFloor(ServerLevel server, BlockPos center) {
        int radius = (int) Math.ceil(getBbWidth() / 2);
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            BlockPos pos = center.offset(x, 0, z);
            BlockState original = server.getBlockState(pos);
            if (original.is(Blocks.BEDROCK) || original.getDestroySpeed(server, pos) < 0 || server.getBlockEntity(pos) != null) continue;
            portalBlocks.putIfAbsent(pos, original);
            server.setBlockAndUpdate(pos, ((x + z) % 2 == 0 ? Blocks.BLACK_CONCRETE : Blocks.BLACK_WOOL).defaultBlockState());
        }
    }

    private void tickPortal() {
        setDeltaMovement(Vec3.ZERO);
        double depth = getBbHeight() + 1;
        if (castTicks <= 20) setPos(portalStart.add(0, -depth * castTicks / 20.0, 0));
        else setPos(portalDestination.add(0, -depth * (40 - Math.min(40, castTicks)) / 20.0, 0));
        hurtMarked = true;
        if (castTicks >= 40) {
            setPos(portalDestination);
            finishMovement();
            playSound(SoundEvents.ENDERMAN_TELEPORT, 2, 0.65F);
            endCast();
        }
    }

    // --- Summoning: the dark portal ---
    public boolean isEmerging() { return entityData.get(CAST) == EMERGE; }
    /**
     * Called when the Rust Ritual summons it: a dark portal opens in the ground at its landing spot and Zasworder
     * starts fully buried below it, then rises slowly out of it (instead of popping into existence).
     */
    public void beginEmergence() {
        if (!(level() instanceof ServerLevel server)) return;
        entityData.set(CAST, EMERGE); castTicks = 0;
        portalStart = position(); portalDestination = position();
        movementWasNoGravity = isNoGravity();
        noPhysics = true; setNoGravity(true); setDeltaMovement(Vec3.ZERO);
        portalFloor(server, BlockPos.containing(portalStart).below());
        setPos(portalStart.add(0, -(getBbHeight() + 1), 0));
        playSound(SoundEvents.ENDERMAN_TELEPORT, 3, 0.4F); playSound(SoundEvents.WITHER_SPAWN, 1.2F, 0.6F);
    }
    /** Rises with an ease-out, so it heaves itself up fast at first and slows down as it stands up out of the portal. */
    private void tickEmerge(ServerLevel server) {
        if (portalStart == null) { endCast(); return; }
        setDeltaMovement(Vec3.ZERO); fallDistance = 0;
        double t = Math.min(1, castTicks / (double) EMERGE_TICKS), eased = 1 - Math.pow(1 - t, 3);
        setPos(portalStart.add(0, -(getBbHeight() + 1) * (1 - eased), 0));
        hurtMarked = true;
        if (castTicks % 3 == 0) {
            server.sendParticles(ParticleTypes.REVERSE_PORTAL, portalStart.x, portalStart.y + 0.2, portalStart.z, 25, getBbWidth() / 2, 0.1, getBbWidth() / 2, 0.15);
            server.sendParticles(ParticleTypes.SQUID_INK, portalStart.x, portalStart.y + 0.3, portalStart.z, 6, getBbWidth() / 2, 0.2, getBbWidth() / 2, 0.02);
        }
        if (castTicks % 20 == 0) playSound(SoundEvents.PORTAL_AMBIENT, 1.5F, 0.5F);
        if (castTicks >= EMERGE_TICKS) {
            finishMovement();
            playSound(UCDM.ZASWORDER_AMBIENT.get(), 3, 1); playSound(UCDM.ZASWORDER_BLADE_DRAW.get(), 2, 0.6F);
            server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1, getZ(), 2, 1, 0.5, 1, 0);
            entityData.set(CAST, 0); globalCooldown = 40;
        }
    }
    /** Client: dark smoke curling off the body while it is still half inside the ground. */
    private void emergeParticles() {
        for (int i = 0; i < 3; i++)
            level().addParticle(ParticleTypes.LARGE_SMOKE, getRandomX(0.6), getY() + getBbHeight() + random.nextDouble() * 0.5, getRandomZ(0.6), 0, 0.03, 0);
    }

    private void launchJump(LivingEntity target) {
        if (distanceTo(target) > 96) { endCast(); return; }
        jumpStart = position(); jumpDestination = target.position(); flightTicks = 0;
        jumpHeight = Math.max(0, Math.min(24, level().getMaxBuildHeight() - getBbHeight() - 1 - Math.max(jumpStart.y, jumpDestination.y)));
        movementWasNoGravity = isNoGravity();
        setNoGravity(true); setDeltaMovement(Vec3.ZERO); setOnGround(false);
    }

    private void tickJump(ServerLevel server) {
        double progress = Math.min(1, ++flightTicks / 40.0);
        Vec3 desired = jumpStart.lerp(jumpDestination, progress).add(0, Math.sin(Math.PI * progress) * jumpHeight, 0);
        move(MoverType.SELF, desired.subtract(position()));
        setDeltaMovement(Vec3.ZERO); fallDistance = 0; hurtMarked = true;
        server.sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 8, 1, 0.5, 1, 0.04);
        if (flightTicks >= 40 || (flightTicks > 20 && (onGround() || verticalCollision)) || (flightTicks > 3 && horizontalCollision)) {
            finishMovement();
            for (LivingEntity victim : victims(server, 6)) damageVictim(victim, Config.ZASWORDER.skill("jump_impact"));
            for (int i = 0; i < 5; i++) {
                double angle = random.nextDouble() * Math.PI * 2;
                Vec3 direction = new Vec3(Math.cos(angle), random.nextDouble() * 0.3 - 0.15, Math.sin(angle)).normalize();
                slash(server, position().add(0, 2, 0), direction, JUMP_SLASH_REACH, Config.ZASWORDER.skill("jump_slash"), random.nextBoolean(), false);
            }
            bladeSound(3, 0.9F);
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 3, 2, 1, 2, 0);
            endCast();
        }
    }

    private void finishMovement() {
        if (portalStart == null && jumpStart == null) return;
        if (portalStart != null) {
            if (portalDestination != null && castTicks > 20) setPos(portalDestination);
            else setPos(portalStart);
        }
        if (level() instanceof ServerLevel server) {
            portalBlocks.forEach((pos, original) -> {
                if (!server.hasChunkAt(pos)) return;
                BlockState current = server.getBlockState(pos);
                if (current.is(Blocks.BLACK_CONCRETE) || current.is(Blocks.BLACK_WOOL)) server.setBlockAndUpdate(pos, original);
            });
        }
        portalBlocks.clear();
        portalStart = null; portalDestination = null; jumpStart = null; jumpDestination = null;
        noPhysics = false; setNoGravity(movementWasNoGravity); setDeltaMovement(Vec3.ZERO); fallDistance = 0;
    }

    void slash(ServerLevel server, Vec3 origin, Vec3 direction, int length, float damage, boolean vertical, boolean leaveRust) {
        if (direction.lengthSqr() < 0.01) return;
        direction = direction.normalize();
        PacketDistributor.sendToPlayersNear(server, null, origin.x, origin.y, origin.z, 128,
                new SlashVisualPayload(origin, direction, length, (float) BLADE_HALF_WIDTH, vertical, false, SlashVisualPayload.VOID));
        Vec3 sideways = new Vec3(-direction.z, 0, direction.x).normalize();
        if (sideways.lengthSqr() < 0.1) sideways = new Vec3(1, 0, 0);
        Vec3 up = direction.cross(sideways).normalize();
        Vec3 blade = vertical ? up : sideways;
        Vec3 normal = vertical ? sideways : up;
        var blocks = new HashSet<BlockPos>();
        for (double distance = 0; distance <= length; distance += 0.5) {
            for (double across = -BLADE_HALF_WIDTH; across <= BLADE_HALF_WIDTH; across += 0.5) {
                Vec3 point = origin.add(direction.scale(distance)).add(blade.scale(across));
                for (double thickness = -CUT_HALF_THICKNESS; thickness <= CUT_HALF_THICKNESS; thickness += 0.5)
                    blocks.add(BlockPos.containing(point.add(normal.scale(thickness))));
            }
        }
        cutBlocks.addAll(blocks);
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(origin, origin.add(direction.scale(length))).inflate(5), e -> BossTargeting.validVictim(this, e))) {
            Vec3 offset = victim.getBoundingBox().getCenter().subtract(origin);
            double forward = offset.dot(direction);
            double size = Math.max(victim.getBbWidth(), victim.getBbHeight()) / 2;
            if (forward >= -size && forward <= length + size && Math.abs(offset.dot(blade)) <= BLADE_HALF_WIDTH + size && Math.abs(offset.dot(normal)) <= CUT_HALF_THICKNESS + 0.25 + size)
                damageVictim(victim, damage);
        }
        if (leaveRust) rustScar(origin.add(direction.scale(length)), direction, vertical);
    }

    /**
     * Rust left where the blade stopped, shaped like the cut instead of scattered: a horizontal slash leaves a
     * crescent across its full width, curving forward like the visual blade; a vertical slash leaves a straight
     * gash along its path, where the edge bit into the ground. Each column gets one block on the surface.
     */
    private void rustScar(Vec3 end, Vec3 direction, boolean vertical) {
        Vec3 forward = new Vec3(direction.x, 0, direction.z);
        forward = forward.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : forward.normalize();
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        var columns = new java.util.LinkedHashSet<BlockPos>();
        if (vertical) {
            for (double along = -4; along <= 1; along += 0.5) columns.add(BlockPos.containing(end.add(forward.scale(along))));
        } else {
            for (double a = -1; a <= 1.0001; a += 0.5 / BLADE_HALF_WIDTH)
                columns.add(BlockPos.containing(end.add(side.scale(a * BLADE_HALF_WIDTH)).add(forward.scale((1 - a * a) * 1.5))));
        }
        rustDeposits.addAll(columns);
    }

    void primordial(ServerLevel server) {
        for (LivingEntity victim : victims(server, 50)) damageVictim(victim, Config.ZASWORDER.skill("primordial_slash"));
        BlockPos center = blockPosition();
        for (int x = -50; x <= 50; x++) for (int z = -50; z <= 50; z++) {
            if (x * x + z * z > 2500) continue;
            for (int y = 0; y <= 4; y++) cutBlocks.add(center.offset(x, y, z));
        }
        PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), 160,
                new SlashVisualPayload(position().add(0, 3, 0), new Vec3(1, 0, 0), 50, 3, false, true, SlashVisualPayload.VOID));
        bladeSound(5, 0.6F);
    }

    void dread(ServerLevel server) {
        for (LivingEntity victim : victims(server, 60)) {
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 3));
            victim.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 80, 2));
            victim.getPersistentData().putUUID("UcdmDreadBoss", getUUID());
            victim.getPersistentData().putLong("UcdmDreadUntil", server.getGameTime() + 80);
            DreadController.lookAt(victim, this);
            if (victim instanceof ServerPlayer player) PacketDistributor.sendToPlayer(player, new DreadLookPayload(getId(), 80));
        }
        playSound(SoundEvents.WARDEN_ROAR, 3, 0.7F);
    }

    private java.util.List<LivingEntity> victims(ServerLevel server, int radius) {
        return server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius),
                e -> BossTargeting.validVictim(this, e) && distanceToSqr(e) <= radius * radius);
    }

    private void damageVictim(LivingEntity victim, float damage) {
        victim.invulnerableTime = 0;
        if (victim.hurt(damageSources().mobAttack(this), damage)) PrimordialOxidation.armor(victim);
    }

    private void processCuts(ServerLevel server) {
        for (int i = 0; i < 512 && !cutBlocks.isEmpty(); i++) {
            BlockPos pos = cutBlocks.removeFirst();
            if (!server.hasChunkAt(pos) || portalBlocks.containsKey(pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!state.isAir() && !state.is(Blocks.BEDROCK) && state.getDestroySpeed(server, pos) >= 0)
                server.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        if (!cutBlocks.isEmpty()) return;
        while (!rustDeposits.isEmpty()) {
            BlockPos surface = rustDeposits.removeFirst();
            if (!server.hasChunkAt(surface)) continue;
            // From the scar point, climb out of solid terrain, then drop to the first solid block below.
            for (int i = 0; i < 8 && !server.getBlockState(surface).canBeReplaced(); i++) surface = surface.above();
            for (int i = 0; i < 16 && server.getBlockState(surface).canBeReplaced(); i++) surface = surface.below();
            BlockPos above = surface.above();
            if (!server.getBlockState(surface).canBeReplaced() && server.isEmptyBlock(above)
                    && !server.getBlockState(surface).is(Blocks.BEDROCK)) server.setBlockAndUpdate(above, UCDM.RUSTED_METAL.get().defaultBlockState());
        }
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (isEmerging() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;   // untouchable while rising
        if (Config.ZASWORDER.passive("immunities") && (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.FALL) || source.is(DamageTypes.CACTUS)
                || source.getEntity() instanceof ZasworderEntity)) return false;
        if (!level().isClientSide && source.getEntity() instanceof LivingEntity attacker && BossTargeting.validVictim(this, attacker)) {
            if (source.getDirectEntity() == attacker) PrimordialOxidation.weapon(attacker);
        }
        boolean hit = super.hurt(source, amount);
        if (hit) BossTargeting.revealAggressor(this, source);
        return hit;
    }
    @Override public boolean hasLineOfSight(Entity target) { return BossTargeting.canSee(this, target); }
    @Override protected SoundEvent getAmbientSound() { return UCDM.ZASWORDER_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WITHER_HURT; }
    @Override protected void playHurtSound(DamageSource source) {
        playSound(getHurtSound(source), getSoundVolume(), 0.5F);
    }
    @Override public boolean fireImmune() { return Config.ZASWORDER.passive("immunities"); }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return !Config.ZASWORDER.passive("immunities") && super.canBeAffected(effect); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !Config.ZASWORDER.passive("immunities") && super.causeFallDamage(distance, multiplier, source); }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); net.megonha.ucdm.network.BossBarStylePayload.show(player, bossBar, "zasworder"); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); bossBar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) { pursuitActivity.clear(); finishMovement(); bossBar.removeAllPlayers(); super.remove(reason); }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("AbilityCooldowns", cooldowns); tag.putInt("GlobalCooldown", globalCooldown);
        if (portalStart != null || jumpStart != null) {
            tag.putInt("MovementCast", entityData.get(CAST)); tag.putInt("CastTicks", castTicks);
            tag.putBoolean("MovementWasNoGravity", movementWasNoGravity);
            Vec3 start = portalStart != null ? portalStart : jumpStart;
            Vec3 destination = portalStart != null ? portalDestination : jumpDestination;
            tag.putDouble("MoveStartX", start.x); tag.putDouble("MoveStartY", start.y); tag.putDouble("MoveStartZ", start.z);
            tag.putDouble("MoveEndX", destination.x); tag.putDouble("MoveEndY", destination.y); tag.putDouble("MoveEndZ", destination.z);
            tag.putInt("FlightTicks", flightTicks); tag.putDouble("JumpHeight", jumpHeight);
            ListTag portals = new ListTag();
            portalBlocks.forEach((pos, state) -> {
                CompoundTag value = new CompoundTag(); value.putLong("Pos", pos.asLong()); value.put("State", NbtUtils.writeBlockState(state)); portals.add(value);
            });
            tag.put("PortalBlocks", portals);
        }
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("AbilityCooldowns");
        System.arraycopy(saved, 0, cooldowns, 0, Math.min(saved.length, cooldowns.length));
        globalCooldown = tag.getInt("GlobalCooldown");
        int movement = tag.getInt("MovementCast");
        if (movement != TELEPORT && movement != JUMP && movement != EMERGE) return;
        Vec3 start = new Vec3(tag.getDouble("MoveStartX"), tag.getDouble("MoveStartY"), tag.getDouble("MoveStartZ"));
        Vec3 destination = new Vec3(tag.getDouble("MoveEndX"), tag.getDouble("MoveEndY"), tag.getDouble("MoveEndZ"));
        movementWasNoGravity = tag.getBoolean("MovementWasNoGravity");
        castTicks = tag.getInt("CastTicks"); entityData.set(CAST, movement); setNoGravity(true);
        if (movement == TELEPORT || movement == EMERGE) {
            portalStart = start; portalDestination = destination; noPhysics = true;
            ListTag portals = tag.getList("PortalBlocks", 10);
            for (int i = 0; i < portals.size(); i++) {
                CompoundTag value = portals.getCompound(i);
                portalBlocks.put(BlockPos.of(value.getLong("Pos")), NbtUtils.readBlockState(level().holderLookup(Registries.BLOCK), value.getCompound("State")));
            }
        } else {
            jumpStart = start; jumpDestination = destination;
            flightTicks = tag.getInt("FlightTicks"); jumpHeight = tag.getDouble("JumpHeight");
        }
    }
}
