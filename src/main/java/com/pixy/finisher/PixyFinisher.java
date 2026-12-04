package com.pixy.finisher;

import com.pixy.finisher.config.PixyConfig;
import com.pixy.finisher.network.FinisherNetworking;
import com.pixy.finisher.server.FinisherManager;
import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Common (server + client) entrypoint. */
public class PixyFinisher implements ModInitializer {
    public static final String MOD_ID = "pixy_finisher";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        PixyConfig.load();
        FinisherNetworking.registerPayloads();
        FinisherManager.init();
        LOGGER.info("Pixy Deadly Finisher initialised");
    }
}
