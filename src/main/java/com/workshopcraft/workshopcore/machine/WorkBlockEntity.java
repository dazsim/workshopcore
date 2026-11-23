package com.workshopcraft.workshopcore.machine;

import com.workshopcraft.workshopcore.compat.CompatContainerBlockEntity;
import com.workshopcraft.workshopcore.compat.ItemContainers;
import com.workshopcraft.workshopcore.compat.Players;
import com.workshopcraft.workshopcore.compat.ValueInput;
import com.workshopcraft.workshopcore.compat.ValueOutput;
import com.workshopcraft.workshopcore.machine.internal.Layout;
import com.workshopcraft.workshopcore.screwdriver.ScrewdriverContext;
import com.workshopcraft.workshopcore.screwdriver.ScrewdriverResult;
import com.workshopcraft.workshopcore.screwdriver.ScrewdriverTarget;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
//? if >=26.1 {
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
//?} else if >=1.20.5 {
/*import com.workshopcraft.workshopcore.compat.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
*///?} else {
/*import com.workshopcraft.workshopcore.compat.DataComponentGetter;
import com.workshopcraft.workshopcore.compat.component.DataComponentMap;
*///?}

/**
 * Processing machine base: sided slots, a drive from its power part, an energy buffer, upgrades, and auto-output on
 * sides toggled with a screwdriver. Saved in Simple Machines' layout (Items, progress, total, energy, worktop,
 * outputs, upgrades) plus Core's drive, board, drive_ticks, drive_total and wc_layout. Tier and panel are block state.
 * Mined, the machine item keeps energy, worktop, upgrades, drive and board through {@link #machineComponents()}.
 */
public abstract class WorkBlockEntity extends CompatContainerBlockEntity implements WorldlyContainer, ScrewdriverTarget {
    public static final int PUSH_INTERVAL = 8;
    public static final int PUSH_COUNT = 16;
    public static final int DATA_PROGRESS = 0, DATA_DRIVE = 1, DATA_ENERGY = 2, DATA_COUNT = 3;

    private NonNullList<ItemStack> items;
    private final int[] slots;
    private final int baseCapacity;
    private final int baseIn;
    private final EnergyBuffer energy;
    private Object energyHandle;
    private int outputs;
    private int pushTimer;
    private Identifier worktop;
    private Identifier panels;
    private Identifier board;
    private Identifier drive;
    private final List<Identifier> upgrades = new ArrayList<>();
    private List<MachineUpgrade> upgradeCache;
    public int progress;
    public int total;
    public int driveTicks;
    public int driveTotal;

    /** Synced 0..1000 values: progress, drive level and energy level. */
    public final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case DATA_PROGRESS -> total <= 0 ? 0 : progress * 1000 / total;
                case DATA_DRIVE -> drive().level(WorkBlockEntity.this);
                case DATA_ENERGY -> energy.permille();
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
        super(type, pos, state);
        this.items = NonNullList.withSize(size, ItemStack.EMPTY);
        this.slots = new int[size];
        for (int i = 0; i < size; i++) slots[i] = i;
        this.baseCapacity = energyCapacity;
        this.baseIn = maxEnergyIn;
        this.energy = new EnergyBuffer(energyCapacity, maxEnergyIn, 0, this::setChanged);
    }

    protected abstract boolean isInput(int slot);

    protected abstract boolean isOutput(int slot);

    /** Base ticks for the job the inputs allow right now, or 0 if there is nothing to do. */
    protected abstract int workTime(ServerLevel level);

    /** Called when progress reaches the job time: consume inputs, produce outputs. */
    protected abstract void finishWork(ServerLevel level);

    /** Extra input filter, e.g. "has a recipe". */
    protected boolean accepts(int slot, ItemStack stack) {
        return true;
    }

    /** Slot burned by {@link Drives#FUEL}, or -1. */
    public int fuelSlot() {
        return -1;
    }

    /** Energy used per working tick by {@link Drives#ENERGY}, before speed scaling. */
    public int energyPerTick() {
        return 10;
    }

    /** Item component types for the mined machine item. Override to use your own (Simple Machines). */
    public MachineComponents machineComponents() {
        return MachineComponents.CORE;
    }

    /** Namespace for bare ids in saved upgrade lists. Defaults to the block entity type's namespace. */
    protected String bareNamespace() {
        return BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(getType()).getNamespace();
    }

    /** Drive when nothing else supplies one. */
    protected Drive fallbackDrive() {
        return Drives.CRANK;
    }

    public MachineCore core() {
        return Assembly.coreFor(getBlockState().getBlock());
    }

    public ChassisTier tier() {
        return getBlockState().getBlock() instanceof MachineBlock mb ? mb.tier(getBlockState()) : ChassisTier.BASIC;
    }

    public String panel() {
        return getBlockState().getBlock() instanceof MachineBlock mb ? mb.panel(getBlockState()) : Finishes.NONE;
    }

    /** The worktop item id, falling back to the machine block's default. */
    public Identifier worktop() {
        if (worktop != null) return worktop;
        return getBlockState().getBlock() instanceof MachineBlock mb ? mb.defaultWorktop() : null;
    }

    /** The panels item fitted, falling back to the registered panels for the block's finish. */
    public Identifier panels() {
        if (panels != null) return panels;
        final String finish = panel();
        return Finishes.NONE.equals(finish) ? null : Finishes.panels(finish);
    }

    public Identifier board() {
        return board;
    }

    /** The power part item id, or null. */
    public Identifier driveId() {
        return drive;
    }

    public PowerPart powerPart() {
        return PowerParts.get(drive);
    }

    public List<Identifier> upgrades() {
        return Collections.unmodifiableList(upgrades);
    }

    public List<MachineUpgrade> upgradeList() {
        if (upgradeCache == null) {
            final List<MachineUpgrade> out = new ArrayList<>();
            for (Identifier id : upgrades) {
                final MachineUpgrade u = Assembly.upgrade(id);
                if (u != null) out.add(u);
            }
            upgradeCache = List.copyOf(out);
        }
        return upgradeCache;
    }

    /** Power part drive, then a drive upgrade, then the core's default drive, then {@link #fallbackDrive()}. */
    public Drive drive() {
        final PowerPart p = powerPart();
        if (p != null && p.drive() != null) return p.drive();
        for (MachineUpgrade u : upgradeList()) if (u.drive() != null) return u.drive();
        final MachineCore c = core();
        if (c != null && c.defaultDrive() != null) return c.defaultDrive();
        return fallbackDrive();
    }

    /** Work speed in percent: tier speed plus upgrade speed. */
    public int speed() {
        int s = (int) Math.round(tier().speed() * 100);
        for (MachineUpgrade u : upgradeList()) s += u.speed();
        return Math.max(1, s);
    }

    /** Energy capacity in percent: tier storage plus upgrade storage. */
    public int storage() {
        int s = (int) Math.round(tier().storage() * 100);
        for (MachineUpgrade u : upgradeList()) s += u.storage();
        return Math.max(0, s);
    }

    public EnergyBuffer energy() {
        return energy;
    }

    /** One cached loader handle per machine, used by the loader adapters. */
    @SuppressWarnings("unchecked")
    public <T> T energyHandle(Function<EnergyBuffer, T> factory) {
        if (energyHandle == null) energyHandle = factory.apply(energy);
        return (T) energyHandle;
    }

    protected void applyParts() {
        upgradeCache = null;
        final PowerPart p = powerPart();
        final int floor = p == null ? 0 : p.capacityFloor();
        energy.capacity = Math.max(floor, (int) ((long) baseCapacity * storage() / 100));
        energy.maxIn = p != null && p.intake() > 0 ? p.intake() : (int) ((long) baseIn * storage() / 100);
        energy.energy = Math.min(energy.energy, energy.capacity);
    }

    /** Copies the parts from a finished chassis. Called by {@link Assembly}. */
    void fromChassis(Parts c) {
        worktop = c.worktop;
        panels = c.panels;
        board = c.board;
        drive = c.drive;
        upgrades.clear();
        upgrades.addAll(c.upgrades);
        applyParts();
        sync();
    }

    /** The parts that go back on the chassis on disassembly, all but the worktop. */
    Parts toParts() {
        final Parts c = new Parts();
        c.core = Assembly.coreItem(core());
        c.board = board != null ? board : CoreParts.CONTROL_BOARD.id();
        c.drive = drive;
        c.panels = panels();
        c.upgrades.addAll(upgrades);
        return c;
    }

    public boolean crank(Player player) {
        return drive().crank(this, player);
    }

    public boolean outputs(Direction side) {
        return (outputs & (1 << side.ordinal())) != 0;
    }

    public void toggleOutput(Direction side) {
        outputs ^= 1 << side.ordinal();
        sync();
    }

    /** 0 when empty, else 1 + 14 * energy / capacity. */
    public int comparatorSignal() {
        if (energy.energy <= 0 || energy.capacity <= 0) return 0;
        return 1 + (int) (14L * energy.energy / energy.capacity);
    }

    public void tick(ServerLevel level) {
        final int time = workTime(level);
        boolean worked = false;
        if (time <= 0) {
            if (progress != 0) {
                progress = 0;
                setChanged();
            }
        } else {
            final int speed = speed();
            total = Math.max(1, (int) ((long) time * 100 / speed));
            if (drive().run(this, level, (int) ((long) energyPerTick() * speed / 100))) {
                worked = true;
                if (++progress >= total) {
                    progress = 0;
                    finishWork(level);
                }
                setChanged();
            }
        }
        setLit(level, worked);
        if (outputs != 0 && ++pushTimer >= PUSH_INTERVAL) {
            pushTimer = 0;
            for (Direction d : Direction.values()) if (outputs(d)) Transfer.push(level, worldPosition, d, PUSH_COUNT, s -> true);
        }
    }

    protected void setLit(ServerLevel level, boolean lit) {
        final BlockState s = getBlockState();
        if (s.hasProperty(MachineBlock.LIT) && s.getValue(MachineBlock.LIT) != lit) {
            level.setBlock(worldPosition, s.setValue(MachineBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }

    /** True if stack fits entirely into slot. */
    public boolean fits(int slot, ItemStack stack) {
        final ItemStack cur = getItem(slot);
        if (cur.isEmpty()) return true;
        //? if >=1.20.5 {
        final boolean same = ItemStack.isSameItemSameComponents(cur, stack);
        //?} else {
        /*final boolean same = ItemStack.isSameItemSameTags(cur, stack);
        *///?}
        return same && cur.getCount() + stack.getCount() <= Math.min(getMaxStackSize(), cur.getMaxStackSize());
    }

    /** Adds stack to slot, assuming {@link #fits}. */
    public void store(int slot, ItemStack stack) {
        final ItemStack cur = getItem(slot);
        if (cur.isEmpty()) setItem(slot, stack.copy());
        else cur.grow(stack.getCount());
        setChanged();
    }

    public void dropContents() {
        if (level != null) Containers.dropContents(level, worldPosition, this);
        clearContent();
    }

    protected void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public ScrewdriverResult useScrewdriver(ScrewdriverContext ctx) {
        if (ctx.level().isClientSide()) return ScrewdriverResult.SUCCESS;
        if (ctx.player().isShiftKeyDown()) {
            return Assembly.disassemble(ctx.level(), ctx.pos(), this) ? ScrewdriverResult.SUCCESS : ScrewdriverResult.PASS;
        }
        final Direction side = ctx.face();
        toggleOutput(side);
        Players.overlay(ctx.player(), Component.translatable(outputs(side) ? "message.workshopcore.machine.output_on" : "message.workshopcore.machine.output_off",
                Component.translatable("direction.workshopcore." + side.getName())));
        Assembly.ratchet(ctx.level(), ctx.pos());
        return ScrewdriverResult.SUCCESS;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == fuelSlot()) return Fuels.isFuel(level, stack);
        return isInput(slot) && accepts(slot, stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return slots;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return isOutput(slot);
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        final String ns = bareNamespace();
        items = NonNullList.withSize(slots.length, ItemStack.EMPTY);
        ItemContainers.loadAllItems(in, items);
        worktop = Layout.id(in.getStringOr("worktop", ""), ns);
        panels = Layout.id(in.getStringOr("panels", ""), ns);
        board = Layout.id(in.getStringOr("board", ""), ns);
        drive = Layout.id(in.getStringOr("drive", ""), ns);
        upgrades.clear();
        upgrades.addAll(Layout.ids(in.getStringOr("upgrades", ""), ns));
        applyParts();
        energy.load(in, "energy");
        progress = in.getIntOr("progress", 0);
        total = in.getIntOr("total", 0);
        driveTicks = in.getIntOr("drive_ticks", 0);
        driveTotal = in.getIntOr("drive_total", 0);
        outputs = in.getIntOr("outputs", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        out.putInt(Layout.KEY, Layout.CURRENT);
        ItemContainers.saveAllItems(out, items);
        energy.save(out, "energy");
        out.putInt("progress", progress);
        out.putInt("total", total);
        out.putString("worktop", Layout.str(worktop));
        out.putString("panels", Layout.str(panels));
        out.putString("upgrades", Layout.join(upgrades));
        out.putString("drive", Layout.str(drive));
        out.putString("board", Layout.str(board));
        out.putInt("drive_ticks", driveTicks);
        out.putInt("drive_total", driveTotal);
        out.putInt("outputs", outputs);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder b) {
        super.collectImplicitComponents(b);
        final MachineComponents c = machineComponents();
        if (c.energy() != null && energy.energy > 0) b.set(c.energy(), energy.energy);
        if (c.worktop() != null && worktop != null) b.set(c.worktop(), worktop.toString());
        if (c.upgrades() != null && !upgrades.isEmpty()) b.set(c.upgrades(), Layout.join(upgrades));
        if (c.drive() != null && drive != null) b.set(c.drive(), drive.toString());
        if (c.board() != null && board != null) b.set(c.board(), board.toString());
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter in) {
        super.applyImplicitComponents(in);
        final MachineComponents c = machineComponents();
        final String ns = bareNamespace();
        if (c.worktop() != null && in.get(c.worktop()) != null) worktop = Layout.id(in.get(c.worktop()), ns);
        if (c.upgrades() != null && in.get(c.upgrades()) != null) {
            upgrades.clear();
            upgrades.addAll(Layout.ids(in.get(c.upgrades()), ns));
        }
        if (c.drive() != null && in.get(c.drive()) != null) drive = Layout.id(in.get(c.drive()), ns);
        if (c.board() != null && in.get(c.board()) != null) board = Layout.id(in.get(c.board()), ns);
        applyParts();
        if (c.energy() != null) {
            final Integer e = in.get(c.energy());
            if (e != null) energy.energy = Math.min(energy.capacity, Math.max(0, e));
        }
    }

    @Override
    public void removeComponentsFromTag(ValueOutput out) {
        super.removeComponentsFromTag(out);
        final MachineComponents c = machineComponents();
        if (c.energy() != null) out.discard("energy");
        if (c.worktop() != null) out.discard("worktop");
        if (c.upgrades() != null) out.discard("upgrades");
        if (c.drive() != null) out.discard("drive");
        if (c.board() != null) out.discard("board");
    }

    /** 1.20.1 item and block entity NBT key for the machine components. */
    public String componentStorageKey() {
        return machineComponents().storageKey();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    //? if forge {
    /*private final com.workshopcraft.workshopcore.forge.ForgeMachines.Caps forgeCaps = new com.workshopcraft.workshopcore.forge.ForgeMachines.Caps(this);

    @Override
    public <T> net.minecraftforge.common.util.LazyOptional<T> getCapability(net.minecraftforge.common.capabilities.Capability<T> cap, Direction side) {
        final net.minecraftforge.common.util.LazyOptional<T> r = forgeCaps.get(cap, side);
        return r != null ? r : super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        forgeCaps.invalidate();
    }
    *///?}
}
