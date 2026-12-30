package dev.kiltfix.equipment;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class EquipmentFixMod implements ModInitializer {
    public static final String MOD_ID = "epicfight_kilt_equipment_fix";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Initialized {} equipment change bridge", MOD_ID);
    }
}
