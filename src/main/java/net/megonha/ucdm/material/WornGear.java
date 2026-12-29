package net.megonha.ucdm.material;

import java.util.HashMap;
import java.util.Map;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * 0.97.0 shortened the life of the armour from adamantite to niobium (that of the tools is as it was again). What was already worn past its new life would break at
 * its next use: whoever carries such a piece gets it as worn as it was, in proportion to the life it used to have.
 */
public final class WornGear {
    private WornGear() { }
    /** How long the armour of each metal used to last: its durability multiplier. */
    private static final Map<String, Integer> BEFORE = Map.of("adamantite", 50, "platinum", 65, "cobalt", 65, "titanium", 75, "tungsten", 100, "californium", 130, "ultracarbon", 200, "niobium", 300);
    private static final Map<Item, Integer> LIVES = new HashMap<>();
    /** The life that item had before, 0 if it is none of those. */
    static int before(Item item) {
        return LIVES.computeIfAbsent(item, one -> {
            var id = BuiltInRegistries.ITEM.getKey(one); int cut = id.getPath().indexOf('_');
            Integer old = cut < 0 || !UCDM.MODID.equals(id.getNamespace()) ? null : BEFORE.get(id.getPath().substring(0, cut));
            return old != null && one instanceof ArmorItem armor ? armor.getType().getDurability(old) : 0;
        });
    }
    /** Mends that piece if it is worn past its new life; returns whether it was. */
    static boolean mend(ItemStack stack) {
        Integer worn = stack.get(DataComponents.DAMAGE);
        if (worn == null || worn < stack.getMaxDamage() || !stack.isDamageableItem()) return false;
        int before = before(stack.getItem());
        if (before == 0) return false;
        stack.set(DataComponents.DAMAGE, Math.min(stack.getMaxDamage() - 1, (int) ((long) worn * stack.getMaxDamage() / before)));
        return true;
    }
    public static void tick(PlayerTickEvent.Pre event) {
        if (event.getEntity().level().isClientSide) return;
        var inventory = event.getEntity().getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) { ItemStack stack = inventory.getItem(i); if (!stack.isEmpty()) mend(stack); }
    }
}
