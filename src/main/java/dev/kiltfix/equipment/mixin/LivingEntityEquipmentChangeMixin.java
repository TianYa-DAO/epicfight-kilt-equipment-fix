package dev.kiltfix.equipment.mixin;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LivingEntity.class)
public abstract class LivingEntityEquipmentChangeMixin {
    @Shadow
    private native ItemStack getLastHandItem(EquipmentSlot slot);

    @Shadow
    private native ItemStack getLastArmorItem(EquipmentSlot slot);

    @Redirect(
        method = "collectEquipmentChanges",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"
        )
    )
    private ItemStack epicfightKiltEquipmentFix$publishEquipmentChange(LivingEntity entity, EquipmentSlot slot) {
        ItemStack newStack = entity.getItemBySlot(slot);
        ItemStack oldStack = slot.getType() == EquipmentSlot.Type.HAND
            ? this.getLastHandItem(slot)
            : this.getLastArmorItem(slot);
        if (entity.equipmentHasChanged(oldStack, newStack)) {
            MinecraftForge.EVENT_BUS.post(new LivingEquipmentChangeEvent(entity, slot, oldStack, newStack));
        }
        return newStack;
    }
}
