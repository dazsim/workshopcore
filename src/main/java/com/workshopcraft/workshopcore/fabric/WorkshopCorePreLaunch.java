package com.workshopcraft.workshopcore.fabric;

import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

/** Lets Core register its feature content on first use, whichever mod initialises first. */
public class WorkshopCorePreLaunch implements PreLaunchEntrypoint {
    @Override
    public void onPreLaunch() {
        com.workshopcraft.workshopcore.machine.internal.CoreContent.earlyInit = () -> {
            try {
                Class.forName("com.workshopcraft.workshopcore.fabric.FabricFeatures").getMethod("init").invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        };
    }
}
