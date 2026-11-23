package com.workshopcraft.workshopcore.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * alpha.1 base kept for porting: workTime/finishWork on top of {@link MachineBlockEntity}, with the old per-mille
 * {@link #data}. New code should use {@link ProcessMachine} and {@link MachineMenuData}. Removed before 1.0.0.
 */
@Deprecated
public abstract class WorkBlockEntity extends MachineBlockEntity {
    public static final int DATA_PROGRESS = 0, DATA_DRIVE = 1, DATA_ENERGY = 2, DATA_COUNT = 3;

    /** Synced 0..1000 values: progress, drive gauge and energy level. */
    public final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case DATA_PROGRESS -> total <= 0 ? 0 : progress * 1000 / total;
                case DATA_DRIVE -> drive().gauge(WorkBlockEntity.this);
                case DATA_ENERGY -> energy().permille();
                default -> 0;
            };
        }

        @Override
        public void set(int i, int v) {
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    protected WorkBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int size, int energyCapacity, int maxEnergyIn) {
        super(type, pos, state, size, energyCapacity, maxEnergyIn);
    }

    @Override
    protected abstract boolean isInput(int slot);

    @Override
    protected abstract boolean isOutput(int slot);

    /** Base ticks for the job the inputs allow right now, or 0 if there is nothing to do. */
    protected abstract int workTime(ServerLevel level);

    /** Called when progress reaches the job time: consume inputs, produce outputs. */
    protected abstract void finishWork(ServerLevel level);

    @Override
    protected boolean work(ServerLevel level) {
        final int time = workTime(level);
        if (time <= 0) {
            if (progress != 0) {
                progress = 0;
                setChanged();
            }
            return false;
        }
        total = Math.max(1, (int) Math.round(time / Math.max(0.01, tier().speed())));
        if (!tryStep(energyPerStep())) return false;
        if (++progress >= total) {
            progress = 0;
            finishWork(level);
        }
        setChanged();
        return true;
    }
}
