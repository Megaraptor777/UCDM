package net.megonha.ucdm.tech;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.megonha.ucdm.entity.FieldGuideDiscovery;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The field camera, an early-game companion to the Field Guide. Each shot uses a sheet of paper and prints a
 * photograph that names every catalogued mob in the frame: within {@value #RANGE} blocks, inside the lens's view
 * ({@value #HALF_ANGLE}° around the crosshair) and not hidden behind blocks. Photographing a Field Guide creature
 * fills in the second part of its page.
 */
public class CameraItem extends Item {
    public static final double RANGE = 48, HALF_ANGLE = 35;
    public static final int COOLDOWN = 20;

    public CameraItem(Properties properties) { super(properties); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack camera = player.getItemInHand(hand);
        player.getCooldowns().addCooldown(this, COOLDOWN);
        if (level.isClientSide) net.megonha.ucdm.client.TerminalHud.flash();
        else if (player instanceof ServerPlayer server) shoot(server);
        return InteractionResultHolder.sidedSuccess(camera, level.isClientSide);
    }

    /** Everything catalogued that the camera sees, nearest first. */
    public static List<LivingEntity> inFrame(Player player) {
        Vec3 eye = player.getEyePosition(), look = player.getViewVector(1);
        double cos = Math.cos(HALF_ANGLE * Mth.DEG_TO_RAD);
        List<LivingEntity> subjects = new ArrayList<>(player.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, eye).inflate(RANGE), entity ->
                entity != player && entity.isAlive() && !entity.isInvisible() && Specimens.of(entity.getType()).isPresent()
                        && entity.distanceToSqr(eye) <= RANGE * RANGE && framed(entity, eye, look, cos) && player.hasLineOfSight(entity)));
        subjects.sort(Comparator.comparingDouble(entity -> entity.distanceToSqr(eye)));
        return subjects;
    }
    /** Any of the body's centre, top or feet inside the view cone: big bosses count even when only part of them shows. */
    private static boolean framed(LivingEntity entity, Vec3 eye, Vec3 look, double cos) {
        AABB box = entity.getBoundingBox();
        for (Vec3 point : List.of(box.getCenter(), new Vec3(box.getCenter().x, box.maxY - 0.2, box.getCenter().z), entity.position())) {
            Vec3 to = point.subtract(eye);
            if (to.lengthSqr() < 1e-4 || to.normalize().dot(look) >= cos) return true;
        }
        return false;
    }

    /** Takes the picture: costs one paper (free in Creative), prints the photograph and fills in the Field Guide. */
    public static Photo shoot(ServerPlayer player) {
        Level level = player.level();
        if (!player.getAbilities().instabuild && !takePaper(player)) {
            player.displayClientMessage(Component.translatable("tech.ucdm.camera.no_paper").withStyle(ChatFormatting.RED), true);
            level.playSound(null, player.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6F, 1.4F);
            return null;
        }
        List<String> subjects = new ArrayList<>();
        for (LivingEntity subject : inFrame(player)) subjects.add(Specimens.of(subject.getType()).orElseThrow().id());
        Photo photo = new Photo(subjects, (int) (level.getDayTime() / 24000L) + 1);
        ItemStack print = new ItemStack(TechContent.PHOTOGRAPH.get());
        print.set(TechContent.PHOTO.get(), photo);
        if (!player.getInventory().add(print)) player.drop(print, false);
        for (String id : photo.counts().keySet()) FieldGuideDiscovery.photograph(player, id);
        player.displayClientMessage(subjects.isEmpty() ? Component.translatable("tech.ucdm.camera.empty").withStyle(ChatFormatting.GRAY)
                : Component.translatable("tech.ucdm.camera.taken", describe(photo)).withStyle(ChatFormatting.YELLOW), true);
        level.playSound(null, player.blockPosition(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 1, 1.7F);
        return photo;
    }

    private static boolean takePaper(Player player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(Items.PAPER)) { stack.shrink(1); return true; }
        }
        return false;
    }

    /** "2× Harker, Bogaras" */
    public static MutableComponent describe(Photo photo) {
        MutableComponent text = Component.empty();
        boolean first = true;
        for (Map.Entry<String, Integer> entry : photo.counts().entrySet()) {
            if (!first) text.append(", ");
            first = false;
            if (entry.getValue() > 1) text.append(entry.getValue() + "× ");
            text.append(Specimens.byId(entry.getKey()).map(s -> s.entityType().getDescription()).orElse(Component.literal(entry.getKey())));
        }
        return text;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.ucdm.camera.tooltip").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
