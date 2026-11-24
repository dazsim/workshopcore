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
import java.util.function.BiFunction;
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
 * Machine base in Simple Machines' model. Each tick runs {@link #work} 1 + extra half steps / 2 times; the drive pays
 * for each step through {@link #tryStep}. Sided slots, an energy buffer sized by tier and upgrades, per-side energy
 * in and out, an {@link #exposed()} gate, auto-output on sides toggled with a screwdriver, optional ownership.
 * Saved in Simple Machines' layout (Items, progress, total, energy, worktop, outputs, upgrades, owner, private) plus
 * Core's drive, board, panels, drive_ticks, drive_total and wc_layout. Tier and panel are block state. Mined, the
 * machine item keeps energy, worktop, upgrades, drive, board and panels through {@link #machineComponents()}.
 * A chassis is optional: a machine block entity placed on its own works with its core's default drive.
 */
public abstract class MachineBlockEntity extends CompatContainerBlockEntity implements WorldlyContainer, ScrewdriverTarget {
    public static final int PUSH_INTERVAL = 8;
    public static final int PUSH_COUNT = 16;
    private static final int[] NO_SLOTS = new int[0];

    private NonNullList<ItemStack> items;
    private final int[] slots;
    private final int baseCapacity;
    private final int baseIn;
    private final int baseOut;
    private final EnergyBuffer energy;
    private final Object[] energyHandles = new Object[7];
    private final Ownership ownership = new Ownership(this::sync);
    private final MachineMenuData menuData = new MachineMenuData(this);
    private final List<MachineTank> tanks = new ArrayList<>();
    private final FluidSides fluidSides = new FluidSides().listen(this::fluidSidesChanged);
    private FluidAccess tankAccess;
    private ContainerData tankMenuData;
    private int outputs;
    private int boost;
    private int pushStart;
    private long overUntil;
    private final ForeignWindow[] foreign = new ForeignWindow[7];
    private int redstone;
    private int capState = -1;
    private Boolean hasOutputs;
    private Identifier worktop;
    private Identifier panels;
    private Identifier board;
    private Identifier drive;
    private final List<Identifier> upgrades = new ArrayList<>();
    private List<MachineUpgrade> upgradeCache;
    private Drive driveCache;
    private int halfSteps;
    public int progress;
    public int total;
    public int driveTicks;
    public int driveTotal;

    protected MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int size, int energyCapacity, int maxEnergyIn) {
        this(type, pos, state, size, energyCapacity, maxEnergyIn, 0);
    }

    /** maxEnergyOut above 0 makes a producer: energy is exposed whatever the drive, and pushed out of {@link #energyOut} sides. */
    protected MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int size, int energyCapacity, int maxEnergyIn, int maxEnergyOut) {
        super(type, pos, state);
        this.items = NonNullList.withSize(size, ItemStack.EMPTY);
        this.slots = new int[size];
        for (int i = 0; i < size; i++) slots[i] = i;
        this.baseCapacity = energyCapacity;
        this.baseIn = maxEnergyIn;
        this.baseOut = maxEnergyOut;
        this.energy = new EnergyBuffer(energyCapacity, maxEnergyIn, maxEnergyOut, this::setChanged);
    }

    /** One work step. Return true if the machine worked (lit). Pay for it with {@link #tryStep}. */
    protected abstract boolean work(ServerLevel level);

    protected boolean isInput(int slot) {
        return false;
    }

    protected boolean isOutput(int slot) {
        return false;
    }

    /** Extra input filter, e.g. "has a recipe". */
    protected boolean accepts(int slot, ItemStack stack) {
        return true;
    }

    /** Called when an input slot's item or count changes through the container. */
    protected void onInputChanged(int slot) {
    }

    /** Slot burned by {@link Drives#FUEL}, or -1. */
    public int fuelSlot() {
        return -1;
    }

    /** FE per work step for {@link Drives#ENERGY}. */
    public int energyPerStep() {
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

    /** Gate for every capability: items, energy. False hides the machine from pipes and cables. */
    public boolean exposed() {
        return true;
    }

    /** True if energy enters on side (null = unsided). Default: any side while maxIn is above 0. */
    public boolean energyIn(Direction side) {
        return energy.maxIn > 0;
    }

    /** True if energy leaves on side (null = unsided). Default: any side while maxOut is above 0. */
    public boolean energyOut(Direction side) {
        return energy.maxOut > 0;
    }

    /** True if the machine has energy to show: the drive uses it, or it produces. */
    public boolean hasEnergy() {
        return drive().usesEnergy() || baseOut > 0;
    }

    /** What loaders check before handing out an energy handle for side. */
    public final boolean energyExposed(Direction side) {
        return exposed() && hasEnergy() && (side == null || energyIn(side) || energyOut(side));
    }

    /** True if any slot is an output; the screwdriver output toggle only runs then. */
    public boolean hasOutputs() {
        if (hasOutputs == null) {
            boolean any = false;
            for (int s : slots) any |= isOutput(s);
            hasOutputs = any;
        }
        return hasOutputs;
    }

    /** Output sides bitmask for a newly built or placed machine. */
    public int defaultOutputs(BlockState state) {
        return 0;
    }

    public MachineCore core() {
        return Assembly.coreFor(getBlockState().getBlock());
    }

    public MachineBlock machineBlock() {
        return getBlockState().getBlock() instanceof MachineBlock mb ? mb : null;
    }

    public ChassisTier tier() {
        final MachineBlock mb = machineBlock();
        return mb != null ? mb.tier(getBlockState()) : ChassisTier.BASIC;
    }

    public String panel() {
        final MachineBlock mb = machineBlock();
        return mb != null ? mb.panel(getBlockState()) : Finishes.NONE;
    }

    /** The worktop item id, falling back to the machine block's default. */
    public Identifier worktop() {
        if (worktop != null) return worktop;
        final MachineBlock mb = machineBlock();
        return mb != null ? mb.defaultWorktop() : null;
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

    /** Power part drive, then a drive upgrade, then the core's default drive, then {@link #fallbackDrive()}. Cached. */
    public Drive drive() {
        if (driveCache == null) driveCache = resolveDrive();
        return driveCache;
    }

    private Drive resolveDrive() {
        final PowerPart p = powerPart();
        if (p != null && p.drive() != null) return p.drive();
        for (MachineUpgrade u : upgradeList()) if (u.drive() != null) return u.drive();
        final MachineCore c = core();
        if (c != null && c.defaultDrive() != null) return c.defaultDrive();
        return fallbackDrive();
    }

    /** Sum of the upgrades' extra half steps. */
    public int extraHalfSteps() {
        return halfSteps;
    }

    /** Lets the drive pay for one step costing cost FE. */
    public boolean tryStep(int cost) {
        return drive().tryStep(this, cost);
    }

    public EnergyBuffer energy() {
        return energy;
    }

    // ---- fluids

    /** Adds a fluid tank; call from the constructor. Tanks are saved, exposed to pipes and kept on the mined item. */
    protected final MachineTank addTank(MachineTank tank) {
        tanks.add(tank.listen(this::setChanged));
        tankAccess = null;
        tankMenuData = null;
        return tank;
    }

    public List<MachineTank> tanks() {
        return Collections.unmodifiableList(tanks);
    }

    public MachineTank tank(int i) {
        return tanks.get(i);
    }

    /** All tanks as one handler with no side rules, e.g. for {@link FluidTanks#useItem}. Null without tanks. */
    public FluidAccess tankAccess() {
        if (tankAccess == null && !tanks.isEmpty()) tankAccess = FluidAccess.of(tanks);
        return tankAccess;
    }

    /** What pipes get on side (null = unsided): the tanks under {@link #fluidSides()}, or null. Override for a custom handler. */
    public FluidAccess fluidAccess(Direction side) {
        if (tanks.isEmpty() || !exposed()) return null;
        return fluidSides.on(tankAccess(), side);
    }

    /** Per-side fluid rules, separate from the item outputs. Saved as "fluid_sides". */
    public FluidSides fluidSides() {
        return fluidSides;
    }

    /** Synced tank values for menus, see {@link TankMenuData}. */
    public ContainerData tankMenuData() {
        if (tankMenuData == null) tankMenuData = TankMenuData.of(tanks.isEmpty() ? FluidAccess.of(List.of()) : tankAccess());
        return tankMenuData;
    }

    /** mB pushed out of each {@link FluidSides#pushes} side every {@link #PUSH_INTERVAL} ticks. */
    protected int fluidPushRate() {
        return FluidTanks.BUCKET;
    }

    protected void pushFluids(ServerLevel level) {
        for (Direction d : Direction.values()) {
            if (fluidSides.pushes(d)) Transfer.pushFluid(level, worldPosition, d, fluidPushRate(), f -> true);
        }
    }

    private void fluidSidesChanged() {
        setChanged();
        invalidateCapabilities();
    }

    private static String tankKey(int i) {
        return i == 0 ? "fluid" : "fluid_" + i;
    }

    /** Synced menu values, see {@link MachineMenuData}. */
    public ContainerData menuData() {
        return menuData;
    }

    /** One cached loader handle per side (index 6 for null), used by the loader adapters. */
    @SuppressWarnings("unchecked")
    public <T> T energyHandle(Direction side, BiFunction<MachineBlockEntity, Direction, T> factory) {
        final int i = side == null ? 6 : side.ordinal();
        if (energyHandles[i] == null) energyHandles[i] = factory.apply(this, side);
        return (T) energyHandles[i];
    }

    /** Recomputes drive, energy size and step boost from the parts. Called when parts change. */
    protected void applyParts() {
        final Drive before = driveCache;
        upgradeCache = null;
        driveCache = null;
        final PowerPart p = powerPart();
        int floor = p == null ? 0 : p.capacityFloor();
        double storageAdd = 0, intakeAdd = 0;
        int half = 0;
        for (MachineUpgrade u : upgradeList()) {
            storageAdd += u.storageAdd();
            intakeAdd += u.intakeAdd();
            half += u.extraHalfSteps();
            floor = Math.max(floor, u.capacityFloor());
        }
        halfSteps = half;
        final double ts = tier().storage();
        energy.capacity = Math.max(floor, (int) (baseCapacity * ts * (1 + storageAdd)));
        int in = (int) (baseIn * ts * (1 + intakeAdd));
        final int cap = p != null ? p.intake() : 0;
        if (cap > 0) in = in > 0 ? Math.min(in, cap) : cap;
        else if (in <= 0 && energy.capacity > 0 && drive().usesEnergy()) in = Voltage.LV.rate();
        energy.maxIn = drive().usesEnergy() || baseOut > 0 ? in : 0;
        energy.maxOut = (int) (baseOut * ts);
        energy.energy = Math.min(energy.energy, energy.capacity);
        if (before != null && before != drive()) invalidateCapabilities();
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
        if (c.energy > 0) energy.energy = Math.min(energy.capacity, c.energy);
        outputs = defaultOutputs(getBlockState());
        invalidateCapabilities();
        sync();
    }

    /** The fitted parts, worktop included, as {@link MachineParts}. Energy is set only if the core keeps it on disassembly. */
    public MachineParts parts() {
        final Parts c = toParts();
        c.worktop = worktop;
        return MachineParts.of(c);
    }

    /** The parts that go back on the chassis on disassembly, all but the worktop. */
    Parts toParts() {
        final Parts c = new Parts();
        c.core = Assembly.coreItem(core());
        c.board = board != null ? board : CoreParts.CONTROL_BOARD.id();
        c.drive = drive;
        c.panels = panels();
        c.upgrades.addAll(upgrades);
        final MachineCore core = core();
        if (core != null && core.keepEnergyOnDisassemble()) c.energy = energy.energy;
        return c;
    }

    // ---- voltage

    /** The working voltage: the fitted energy power part's level, else the core's rating. NONE without energy. */
    public Voltage voltage() {
        if (!hasEnergy()) return Voltage.NONE;
        final PowerPart p = powerPart();
        if (p != null && p.voltage() != Voltage.NONE && p.drive() != null && p.drive().usesEnergy()) return p.voltage();
        final MachineCore c = core();
        return c != null ? c.voltage() : Voltage.LV;
    }

    /** Voltage tier this side takes, or -1 if no energy enters there. */
    public int voltageRating(Direction side) {
        return energyIn(side) ? voltage().tier() : -1;
    }

    /** Voltage tier this side sends at, or -1. */
    public int voltageSent(Direction side) {
        return energyOut(side) ? voltage().tier() : -1;
    }

    public Overvoltage overvoltage() {
        final MachineCore c = core();
        return c != null ? c.overvoltage() : CoreConfig.overvoltage();
    }

    /** True if energy at sentTier on side is above the working voltage. */
    public boolean overvolts(Direction side, int sentTier) {
        final int rating = voltageRating(side);
        return rating >= 0 && sentTier > rating;
    }

    /** True while a {@link Overvoltage#REFUSE} machine is being fed above its voltage. It does not work then. */
    public boolean overvolted() {
        return level != null && level.getGameTime() < overUntil;
    }

    /** Energy in from a source at voltage tier sentTier, applying the core's overvoltage rule. Cables call this. */
    public int receiveAtVoltage(Direction side, int sentTier, int amount, boolean simulate) {
        if (!energyExposed(side) || !energyIn(side)) return 0;
        if (overvolts(side, sentTier)) {
            if (!simulate) overvoltageHit();
            return 0;
        }
        return energy.receive(amount, simulate);
    }

    /** Energy in from another mod's cable, which carries no voltage: judged by {@link Voltage#foreignTier}. Loaders call this. */
    public int receiveForeign(Direction side, int amount, boolean simulate) {
        final int tier = foreignTier(side, amount);
        if (!simulate) countForeign(side, amount);
        return receiveAtVoltage(side, tier, amount, simulate);
    }

    /**
     * Tier of foreign energy on side if amount more were offered this tick: {@link Voltage#foreignTier} of the average
     * FE/t over the window. -1 (never over) until the side's window has filled.
     */
    public int foreignTier(Direction side, int amount) {
        final ForeignWindow w = window(side);
        if (w.filled < w.slots.length) return -1;
        final long avg = (w.sum + Math.max(0, amount)) / w.slots.length;
        return Voltage.foreignTier.of((int) Math.min(Integer.MAX_VALUE, avg)).tier();
    }

    /** Adds amount to the FE offered on side this tick. Loaders call this when an offer is final. */
    public void countForeign(Direction side, int amount) {
        final ForeignWindow w = window(side);
        if (amount <= 0) return;
        w.slots[(int) (w.last % w.slots.length)] += amount;
        w.sum += amount;
    }

    private ForeignWindow window(Direction side) {
        final int i = side == null ? 6 : side.ordinal();
        final int n = CoreConfig.foreignWindowTicks();
        ForeignWindow w = foreign[i];
        if (w == null || w.slots.length != n) w = foreign[i] = new ForeignWindow(n);
        w.roll(level == null ? 0 : level.getGameTime());
        return w;
    }

    /** Per side FE offered in each of the last n ticks. A gap of a whole window starts it again, as a new connection. */
    private static final class ForeignWindow {
        final long[] slots;
        long sum;
        long last = Long.MIN_VALUE;
        int filled;

        ForeignWindow(int n) {
            slots = new long[n];
        }

        void roll(long now) {
            if (now == last) return;
            final long gap = now - last;
            if (last == Long.MIN_VALUE || gap < 0 || gap >= slots.length) {
                java.util.Arrays.fill(slots, 0);
                sum = 0;
                filled = 1;
            } else {
                for (long t = last + 1; t <= now; t++) {
                    final int k = (int) (t % slots.length);
                    sum -= slots[k];
                    slots[k] = 0;
                }
                filled = (int) Math.min(slots.length, filled + gap);
            }
            last = now;
        }
    }

    /** Applies the overvoltage rule once: {@link #blow} for BLOW, the refused state for REFUSE. */
    public void overvoltageHit() {
        if (!(level instanceof ServerLevel s)) return;
        if (overvoltage() == Overvoltage.REFUSE) {
            overUntil = s.getGameTime() + 2;
        } else {
            blow(s);
        }
    }

    /** Overvoltage: removes the machine and explodes. Contents are lost, as in Simple Machines. */
    public void blow(ServerLevel level) {
        clearContent();
        Voltage.blow(level, worldPosition);
    }

    /**
     * Pushes energy out of every {@link #energyOut} side that can take it, voltage checked against Core machines.
     * The FE is shared evenly between those sides (each capped at maxOut), and the side that gets any remainder
     * moves on by one each call.
     */
    public int pushEnergy(ServerLevel level) {
        final int first = Math.min(energy.energy, energy.maxOut);
        if (first <= 0) return 0;
        final Direction[] takers = new Direction[6];
        int n = 0;
        for (Direction d : Direction.values()) if (energyOut(d) && takes(level, d, first)) takers[n++] = d;
        if (n == 0) return 0;
        final int start = Math.floorMod(pushStart, n);
        pushStart = start + 1;
        int total = 0;
        for (int k = 0; k < n && energy.energy > 0; k++) {
            final Direction d = takers[(start + k) % n];
            final int left = n - k;
            final int offer = Math.min(energy.maxOut, (energy.energy + left - 1) / left);
            final BlockPos p = worldPosition.relative(d);
            final int got;
            if (level.getBlockEntity(p) instanceof MachineBlockEntity m) {
                got = m.receiveAtVoltage(d.getOpposite(), voltageSent(d), offer, false);
            } else {
                got = EnergyBuffer.pusher.push(level, p, d.getOpposite(), offer);
            }
            if (got > 0) {
                energy.energy -= Math.min(got, energy.energy);
                energy.changed();
                total += got;
            }
        }
        return total;
    }

    private boolean takes(ServerLevel level, Direction d, int offer) {
        final BlockPos p = worldPosition.relative(d);
        final Direction o = d.getOpposite();
        if (level.getBlockEntity(p) instanceof MachineBlockEntity m) {
            return m.energyExposed(o) && m.energyIn(o) && (m.overvolts(o, voltageSent(d)) || m.energy.receive(offer, true) > 0);
        }
        return EnergyBuffer.probe.accepts(level, p, o, offer) > 0;
    }

    // ---- redstone and menu

    /** True if this machine has a redstone mode (Simple Machines' auto crafter). Off by default. */
    public boolean redstoneControl() {
        return false;
    }

    /** 0 always runs, 1 runs with a signal, 2 runs without one. Saved as "redstone". */
    public int redstoneMode() {
        return redstone;
    }

    public void setRedstoneMode(int mode) {
        redstone = Math.floorMod(mode, 3);
        sync();
    }

    /** Next mode; call it from your menu's button. */
    public void cycleRedstone() {
        setRedstoneMode(redstone + 1);
    }

    /** True if the redstone mode lets the machine work now. */
    public boolean redstoneAllows(ServerLevel level) {
        if (!redstoneControl() || redstone == 0) return true;
        final boolean powered = level.hasNeighborSignal(worldPosition);
        return redstone == 1 ? powered : !powered;
    }

    /** Menu slot {@link MachineMenuData#MODE}. Default: the redstone mode. */
    public int menuMode() {
        return redstone;
    }

    /**
     * Menu slot {@link MachineMenuData#INFO}, Simple Machines' layout: upgrade counts in the low 8 bits
     * ({@link #menuUpgrades}), voltage tier + 1 in bits 8 and 9, bit 10 when the machine only sends energy, the
     * drive's {@link Drive#menuFuel} in bits 11 and 12, and bit 13 while {@link #overvolted()}.
     */
    public int menuInfo() {
        final Voltage v = voltage();
        final int tier = v == Voltage.NONE ? 0 : v.tier() + 1;
        final boolean sendsOnly = energy.maxOut > 0 && energy.maxIn <= 0;
        return menuUpgrades() & 0xFF | (tier & 3) << 8 | (sendsOnly ? 1 << 10 : 0) | (fuelSlot() >= 0 ? (drive().menuFuel(this) & 3) << 11 : 0)
                | (overvolted() ? 1 << 13 : 0);
    }

    /** Packed upgrade counts for menus. Default 0; Simple Machines packs 2 bits per upgrade kind. */
    protected int menuUpgrades() {
        return 0;
    }

    // ---- ownership

    /** True if the block was built with {@link MachineBlock.Builder#owned()}. */
    public boolean ownable() {
        final MachineBlock mb = machineBlock();
        return mb != null && mb.owned();
    }

    public Ownership ownership() {
        return ownership;
    }

    /** Lets a non-owner act on a private machine, e.g. a fake player for a conduit. */
    protected boolean actorAllowed(Player player) {
        return false;
    }

    public boolean canOpen(Player player) {
        return !ownable() || ownership.canOpen(player) || actorAllowed(player);
    }

    // ---- interaction

    public boolean crank(Player player) {
        return drive().crank(this, player);
    }

    public boolean outputs(Direction side) {
        return (outputs & (1 << side.ordinal())) != 0;
    }

    public int outputs() {
        return outputs;
    }

    public void setOutputs(int mask) {
        outputs = mask & 63;
        sync();
    }

    public void toggleOutput(Direction side) {
        outputs ^= 1 << side.ordinal();
        sync();
    }

    /** Drops the cached energy and item handles so pipes and cables look again. Call after an energy side change. */
    public void invalidateCapabilities() {
        java.util.Arrays.fill(energyHandles, null);
        if (level != null && !level.isClientSide()) Transfer.invalidator.invalidate(level, worldPosition);
        //? if forge {
        /*forgeCaps.invalidate();
        *///?}
    }

    /** 0 when empty, else 1 + 14 * energy / capacity. */
    public int comparatorSignal() {
        if (energy.energy <= 0 || energy.capacity <= 0) return 0;
        return 1 + (int) (14L * energy.energy / energy.capacity);
    }

    public void tick(ServerLevel level) {
        final int cs = (exposed() ? 1 : 0) | (hasEnergy() ? 2 : 0);
        if (capState >= 0 && cs != capState) invalidateCapabilities();
        capState = cs;
        boost += halfSteps;
        final int runs = 1 + boost / 2;
        boost %= 2;
        boolean worked = false;
        final boolean allowed = redstoneAllows(level) && !overvolted();
        for (int i = 0; allowed && i < runs; i++) {
            if (!work(level)) break;
            worked = true;
        }
        final Drive d = drive();
        d.tick(this, worked);
        setLit(level, worked || d.lit(this));
        if (energy.maxOut > 0 && energy.energy > 0) pushEnergy(level);
        if (outputs != 0 && Math.floorMod(level.getGameTime() + worldPosition.hashCode(), PUSH_INTERVAL) == 0) pushOutputs(level);
        if (fluidSides.pushMask() != 0 && !tanks.isEmpty() && Math.floorMod(level.getGameTime() + worldPosition.hashCode() + 4, PUSH_INTERVAL) == 0) pushFluids(level);
    }

    protected void pushOutputs(ServerLevel level) {
        for (Direction d : Direction.values()) if (outputs(d)) Transfer.push(level, worldPosition, d, PUSH_COUNT, s -> true);
    }

    protected void setLit(ServerLevel level, boolean lit) {
        final BlockState s = getBlockState();
        if (s.hasProperty(MachineBlock.LIT) && s.getValue(MachineBlock.LIT) != lit) {
            level.setBlock(worldPosition, s.setValue(MachineBlock.LIT, lit), Block.UPDATE_ALL);
            final MachineBlock mb = machineBlock();
            if (mb != null && mb.height() > 1) mb.syncUpper(level, worldPosition, s.setValue(MachineBlock.LIT, lit));
        }
    }

    /** True if stack fits entirely into slot. */
    public boolean fits(int slot, ItemStack stack) {
        final ItemStack cur = getItem(slot);
        if (cur.isEmpty()) return true;
        return same(cur, stack) && cur.getCount() + stack.getCount() <= Math.min(getMaxStackSize(), cur.getMaxStackSize());
    }

    protected static boolean same(ItemStack a, ItemStack b) {
        //? if >=1.20.5 {
        return ItemStack.isSameItemSameComponents(a, b);
        //?} else {
        /*return ItemStack.isSameItemSameTags(a, b);
        *///?}
    }

    /** Adds stack to slot, assuming {@link #fits}. */
    public void store(int slot, ItemStack stack) {
        final ItemStack cur = getItem(slot);
        if (cur.isEmpty()) items.set(slot, stack.copy());
        else cur.grow(stack.getCount());
        setChanged();
    }

    /** Puts stack into the output slots, merging first. Returns what did not fit. With simulate, slots are untouched. */
    public ItemStack insertOutput(ItemStack stack, boolean simulate) {
        return insertOutput(stack, -1, simulate);
    }

    /** Puts stack into output slot only (or any output slot when slot is -1). Returns what did not fit. */
    public ItemStack insertOutput(ItemStack stack, int slot, boolean simulate) {
        final ItemStack left = insertInto(stack, slot, simulate);
        if (!simulate) setChanged();
        return left;
    }

    private ItemStack insertInto(ItemStack stack, int only, boolean simulate) {
        ItemStack left = stack.copy();
        for (int pass = 0; pass < 2 && !left.isEmpty(); pass++) {
            for (int s : slots) {
                if (left.isEmpty()) break;
                if (only >= 0 ? s != only : !isOutput(s)) continue;
                final ItemStack cur = items.get(s);
                if (pass == 0 && (cur.isEmpty() || !same(cur, left))) continue;
                if (pass == 1 && !cur.isEmpty()) continue;
                final int max = Math.min(getMaxStackSize(), left.getMaxStackSize());
                final int n = Math.min(left.getCount(), max - cur.getCount());
                if (n <= 0) continue;
                if (!simulate) {
                    if (cur.isEmpty()) items.set(s, left.copyWithCount(n));
                    else cur.grow(n);
                }
                left.shrink(n);
            }
        }
        return left;
    }

    /** True if every stack fits into the output slots together. */
    public boolean outputsFit(List<ItemStack> stacks) {
        return outputsFit(stacks, i -> -1);
    }

    /** True if every stack fits together, stack i going to slotFor(i) (-1 = any output slot). */
    public boolean outputsFit(List<ItemStack> stacks, java.util.function.IntUnaryOperator slotFor) {
        final NonNullList<ItemStack> saved = NonNullList.withSize(items.size(), ItemStack.EMPTY);
        for (int i = 0; i < items.size(); i++) saved.set(i, items.get(i).copy());
        boolean ok = true;
        for (int i = 0; i < stacks.size(); i++) {
            final ItemStack st = stacks.get(i);
            if (st.isEmpty()) continue;
            if (!insertInto(st, slotFor.applyAsInt(i), false).isEmpty()) {
                ok = false;
                break;
            }
        }
        for (int i = 0; i < items.size(); i++) items.set(i, saved.get(i));
        return ok;
    }

    public void dropContents() {
        if (level != null) Containers.dropContents(level, worldPosition, this);
        clearContent();
    }

    protected void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /**
     * Screwdriver order: a private machine refuses anyone but its owner (and {@link #actorAllowed}); sneak
     * disassembles; then the block's {@link MachineInteraction} screwdriver hooks; then the
     * owner of an owned machine toggles private; then, if the machine has outputs, the clicked side's auto-output.
     */
    @Override
    public ScrewdriverResult useScrewdriver(ScrewdriverContext ctx) {
        if (ctx.level().isClientSide()) return ScrewdriverResult.SUCCESS;
        final Player player = ctx.player();
        if (!canOpen(player)) {
            Players.overlay(player, Component.translatable("message.workshopcore.machine.locked"));
            return ScrewdriverResult.SUCCESS;
        }
        if (player.isShiftKeyDown()) {
            return Assembly.disassemble(ctx.level(), worldPosition, this) ? ScrewdriverResult.SUCCESS : ScrewdriverResult.PASS;
        }
        final MachineBlock mb = machineBlock();
        if (mb != null) for (MachineInteraction i : mb.interactions()) if (i.screwdriver(this, ctx)) return ScrewdriverResult.SUCCESS;
        if (ownable() && privateToggleOnScrewdriver() && ownership.toggle(player)) {
            Players.overlay(player, Component.translatable(ownership.isPrivate() ? "message.workshopcore.machine.private" : "message.workshopcore.machine.public"));
            Assembly.ratchet(ctx.level(), worldPosition);
            return ScrewdriverResult.SUCCESS;
        }
        if (!hasOutputs()) return ScrewdriverResult.PASS;
        final Direction side = ctx.face();
        toggleOutput(side);
        Players.overlay(player, Component.translatable(outputs(side) ? "message.workshopcore.machine.output_on" : "message.workshopcore.machine.output_off",
                Component.translatable("direction.workshopcore." + side.getName())));
        Assembly.ratchet(ctx.level(), worldPosition);
        return ScrewdriverResult.SUCCESS;
    }

    /** Whether the owner's plain screwdriver click toggles private (D7). Override to false when a menu button does it. */
    protected boolean privateToggleOnScrewdriver() {
        return true;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        final ItemStack old = getItem(slot);
        final boolean changed = isInput(slot) && (!same(old, stack) || old.getCount() != stack.getCount());
        super.setItem(slot, stack);
        if (changed) onInputChanged(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        final ItemStack r = super.removeItem(slot, count);
        if (!r.isEmpty() && isInput(slot)) onInputChanged(slot);
        return r;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == fuelSlot()) return drive().acceptsFuel(this, stack);
        return isInput(slot) && accepts(slot, stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return exposed() ? slots : NO_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return exposed() && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return exposed() && isOutput(slot);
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
    public boolean stillValid(Player player) {
        return super.stillValid(player) && canOpen(player);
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
        driveCache = null;
        applyParts();
        energy.load(in, "energy");
        progress = in.getIntOr("progress", 0);
        total = in.getIntOr("total", 0);
        driveTicks = in.getIntOr("drive_ticks", 0);
        driveTotal = in.getIntOr("drive_total", 0);
        outputs = in.getIntOr("outputs", 0);
        redstone = Math.floorMod(in.getIntOr("redstone", 0), 3);
        for (int i = 0; i < tanks.size(); i++) tanks.get(i).load(in, tankKey(i));
        fluidSides.load(in, "fluid_sides");
        ownership.load(in);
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
        if (redstone != 0) out.putInt("redstone", redstone);
        for (int i = 0; i < tanks.size(); i++) tanks.get(i).save(out, tankKey(i));
        fluidSides.save(out, "fluid_sides");
        ownership.save(out);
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
        if (c.panels() != null && panels != null) b.set(c.panels(), panels.toString());
        if (c.fluids() != null && !tanks.isEmpty()) {
            final String enc = encodeTanks();
            if (!enc.isEmpty()) b.set(c.fluids(), enc);
        }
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
        if (c.panels() != null && in.get(c.panels()) != null) panels = Layout.id(in.get(c.panels()), ns);
        if (c.fluids() != null && in.get(c.fluids()) != null) decodeTanks(in.get(c.fluids()));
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
        if (c.panels() != null) out.discard("panels");
        if (c.fluids() != null) {
            for (int i = 0; i < tanks.size(); i++) {
                out.discard(tankKey(i));
                out.discard(tankKey(i) + "_amount");
            }
        }
    }

    private String encodeTanks() {
        final StringBuilder b = new StringBuilder();
        boolean any = false;
        for (int i = 0; i < tanks.size(); i++) {
            if (i > 0) b.append(',');
            final String e = tanks.get(i).encode();
            any |= !e.isEmpty();
            b.append(e);
        }
        return any ? b.toString() : "";
    }

    private void decodeTanks(String s) {
        final String[] parts = s.split(",", -1);
        for (int i = 0; i < tanks.size(); i++) tanks.get(i).decode(i < parts.length ? parts[i] : "");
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
