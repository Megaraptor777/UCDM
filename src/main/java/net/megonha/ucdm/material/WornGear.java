package net.megonha.ucdm.material;

import java.util.HashMap;
import java.util.Map;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * 0.97.0 shortened the life of the gear from adamantite to niobium. What was already worn past its new life would break at
 * its next use: whoever carries such a piece gets it as worn as it was, in proportion to the life it used to have.
 */
public final class WornGear {
    private WornGear() { }
    /** How long each metal used to last: the uses of its tools, the durability multiplier of its armour. */
    private static final Map<String, int[]> BEFORE = Map.of("adamantite", new int[]{5000, 50}, "platinum", new int[]{8000, 65}, "cobalt", new int[]{8000, 65},
            "titanium", new int[]{12500, 75}, "tungsten", new int[]{20000, 100}, "californium", new int[]{35000, 130}, "ultracarbon", new int[]{50000, 200}, "niobium", new int[]{80000, 300});
    private static final Map<Item, Integer> LIVES = new HashMap<>();
    /** The life that item had before, 0 if it is none of those. */
    static int before(Item item) {
        return LIVES.computeIfAbsent(item, one -> {
            var id = BuiltInRegistries.ITEM.getKey(one); int cut = id.getPath().indexOf('_');
            int[] old = cut < 0 || !UCDM.MODID.equals(id.getNamespace()) ? null : BEFORE.get(id.getPath().substring(0, cut));
            return old == null ? 0 : one instanceof ArmorItem armor ? armor.getType().getDurability(old[1]) : one instanceof TieredItem ? old[0] : 0;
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
