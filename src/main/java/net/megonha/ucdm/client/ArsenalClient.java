package net.megonha.ucdm.client;

import net.megonha.ucdm.arsenal.Arsenal;
import net.megonha.ucdm.arsenal.MetalBowItem;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;

/** Arsenal Update, client side: the drawing frames of the metal bows and their zoom. */
public final class ArsenalClient {
    private ArsenalClient() { }

    public static void itemProperties(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (var holder : Arsenal.BOWS.values()) {
                MetalBowItem bow = holder.get();
                ItemProperties.register(bow, ResourceLocation.withDefaultNamespace("pull"), (stack, level, entity, seed) ->
                        entity == null || entity.getUseItem() != stack ? 0 : bow.drawn(stack, entity, entity.getUseItemRemainingTicks()) / 20.0F);
                ItemProperties.register(bow, ResourceLocation.withDefaultNamespace("pulling"), (stack, level, entity, seed) ->
                        entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1 : 0);
            }
        });
    }

    /** The vanilla bow narrows the view as it is drawn; the metal bows do the same, at their own drawing speed. */
    public static void fov(ComputeFovModifierEvent event) {
        Player player = event.getPlayer();
        if (!player.isUsingItem() || !(player.getUseItem().getItem() instanceof MetalBowItem bow)) return;
        float drawn = bow.drawn(player.getUseItem(), player, player.getUseItemRemainingTicks()) / 20.0F;
        drawn = drawn > 1 ? 1 : drawn * drawn;
        event.setNewFovModifier(event.getNewFovModifier() * (1.0F - drawn * 0.15F));
    }
}
