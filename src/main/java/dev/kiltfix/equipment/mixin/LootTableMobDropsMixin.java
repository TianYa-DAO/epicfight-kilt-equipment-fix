package dev.kiltfix.equipment.mixin;

import io.github.fabricators_of_create.porting_lib.loot.extensions.LootTableExtensions;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraftforge.common.ForgeHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LootTable.class)
public abstract class LootTableMobDropsMixin {
    @Redirect(
        method = "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;JLjava/util/function/Consumer;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItemsRaw(Lnet/minecraft/world/level/storage/loot/LootContext;Ljava/util/function/Consumer;)V"
        )
    )
    private void epicfightKiltEquipmentFix$applyForgeGlobalLootModifiers(LootTable table, LootContext context, Consumer<ItemStack> consumer) {
        ObjectArrayList<ItemStack> generated = new ObjectArrayList<>();
        table.getRandomItemsRaw(context, generated::add);
        ResourceLocation lootTableId = ((LootTableExtensions) table).getLootTableId();
        List<ItemStack> modified = ForgeHooks.modifyLoot(lootTableId, generated, context);
        for (int i = 0; i < modified.size(); i++) {
            consumer.accept(modified.get(i));
        }
    }
}
