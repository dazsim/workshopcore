package com.workshopcraft.workshopcore.machine;

import com.workshopcraft.workshopcore.Ids;
import com.workshopcraft.workshopcore.WorkshopCore;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Core's drives and the drive registry. */
public final class Drives {
    /** Steps each crank adds, and the most it stores. */
    public static int CRANK_TICKS = 20;
    public static int CRANK_MAX = 100;

    private static final Map<Identifier, Drive> BY_ID = new ConcurrentHashMap<>();

    /** Player cranks the machine with an empty hand. */
    public static final Drive CRANK = register(Ids.of(WorkshopCore.MOD_ID, "crank"), new Drive() {
        @Override
        public boolean tryStep(MachineBlockEntity m, int cost) {
            if (m.driveTicks <= 0) return false;
            m.driveTicks--;
            return true;
        }

        @Override
        public boolean handlesEmptyHand() {
            return true;
        }

        @Override
        public boolean crank(MachineBlockEntity m, Player player) {
            if (m.driveTicks + CRANK_TICKS > CRANK_MAX) return false;
            m.driveTicks += CRANK_TICKS;
            m.driveTotal = CRANK_MAX;
            player.causeFoodExhaustion(0.05f);
            m.getLevel().playSound(null, m.getBlockPos(), SoundEvents.WOODEN_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.4f, 0.8f + 0.4f * m.getLevel().getRandom().nextFloat());
            m.setChanged();
            return true;
        }

        @Override
        public int gauge(MachineBlockEntity m) {
            return Math.min(1000, m.driveTicks * 1000 / CRANK_MAX);
        }
    });

    /** Burns furnace fuel from the machine's fuel slot, only while there is work. */
    public static final Drive FUEL = register(Ids.of(WorkshopCore.MOD_ID, "fuel"), new Drive() {
        @Override
        public boolean tryStep(MachineBlockEntity m, int cost) {
            if (m.driveTicks <= 0) {
                final int slot = m.fuelSlot();
                if (slot < 0 || !(m.getLevel() instanceof ServerLevel level)) return false;
                final ItemStack fuel = m.getItem(slot);
                final int burn = fuel.isEmpty() ? 0 : Fuels.burnTime(level, fuel, m);
                if (burn <= 0) return false;
                m.setItem(slot, Fuels.consume(fuel));
                m.driveTicks = burn;
                m.driveTotal = burn;
            }
            m.driveTicks--;
            return true;
        }

        @Override
        public boolean acceptsFuel(MachineBlockEntity m, ItemStack stack) {
            return Fuels.isFuel(m.getLevel(), stack);
        }

        @Override
        public int gauge(MachineBlockEntity m) {
            return m.driveTotal <= 0 ? 0 : Math.min(1000, m.driveTicks * 1000 / m.driveTotal);
        }
    });

    /** Uses cost FE from the machine's EnergyBuffer per step. */
    public static final Drive ENERGY = register(Ids.of(WorkshopCore.MOD_ID, "energy"), new Drive() {
        @Override
        public boolean tryStep(MachineBlockEntity m, int cost) {
            return m.energy().use(cost);
        }

        @Override
        public int gauge(MachineBlockEntity m) {
            return m.energy().permille();
        }

        @Override
        public boolean usesEnergy() {
            return true;
        }
    });

    private Drives() {
    }

    public static Drive register(Identifier id, Drive drive) {
        BY_ID.put(id, drive);
        return drive;
    }

    public static Drive get(Identifier id) {
        return id == null ? null : BY_ID.get(id);
    }

    public static Identifier id(Drive drive) {
        for (Map.Entry<Identifier, Drive> e : BY_ID.entrySet()) if (e.getValue() == drive) return e.getKey();
        return null;
    }
}
