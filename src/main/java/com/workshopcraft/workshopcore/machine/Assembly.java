package com.workshopcraft.workshopcore.machine;

import com.workshopcraft.workshopcore.Ids;
import com.workshopcraft.workshopcore.compat.Players;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Part assembly on a {@link ChassisBlock}, in Simple Machines' order with a power stage: core, control board, power
 * part, upgrades, panels, worktop (see {@link ChassisStage}). Parts go on by hand and are fixed with a screwdriver;
 * sneaking with a screwdriver takes the outermost part off.
 */
public final class Assembly {
    public static final TagKey<Item> CONTROL_BOARDS = TagKey.create(Registries.ITEM, Ids.of("workshopcore", "control_boards"));
    public static final TagKey<Item> WORKTOPS = TagKey.create(Registries.ITEM, Ids.of("c", "worktops"));
    private static final String MSG = "message.workshopcore.assembly.";

    private static final Map<Identifier, MachineCore> CORES = new ConcurrentHashMap<>();
    private static final Map<Identifier, MachineUpgrade> UPGRADES = new ConcurrentHashMap<>();
    private static final Map<Block, Identifier> CORE_BY_MACHINE = new ConcurrentHashMap<>();

    private Assembly() {
    }

    /** Makes the item with this id a core part. Safe to call before the item is registered. */
    public static void registerCore(Identifier item, MachineCore core) {
        CORES.put(item, core);
        CORE_BY_MACHINE.clear();
    }

    public static void registerUpgrade(Identifier item, MachineUpgrade upgrade) {
        UPGRADES.put(item, upgrade);
    }

    public static MachineCore core(ItemStack stack) {
        return stack.isEmpty() ? null : CORES.get(key(stack));
    }

    public static MachineCore core(Identifier item) {
        return item == null ? null : CORES.get(item);
    }

    /** The core item that builds this machine block, or null. */
    public static Identifier coreItem(MachineCore core) {
        if (core == null) return null;
        for (Map.Entry<Identifier, MachineCore> e : CORES.entrySet()) if (e.getValue() == core) return e.getKey();
        return null;
    }

    /** The core whose machine is this block, or null. */
    public static MachineCore coreFor(Block machine) {
        if (CORE_BY_MACHINE.isEmpty()) {
            for (Map.Entry<Identifier, MachineCore> e : CORES.entrySet()) CORE_BY_MACHINE.putIfAbsent(e.getValue().machine(), e.getKey());
        }
        return core(CORE_BY_MACHINE.get(machine));
    }

    public static MachineUpgrade upgrade(ItemStack stack) {
        return stack.isEmpty() ? null : UPGRADES.get(key(stack));
    }

    public static MachineUpgrade upgrade(Identifier item) {
        return item == null ? null : UPGRADES.get(item);
    }

    public static boolean isPart(ItemStack stack) {
        return core(stack) != null || upgrade(stack) != null || PowerParts.get(stack) != null || stack.is(CONTROL_BOARDS)
                || Finishes.of(stack) != null || stack.is(WORKTOPS);
    }

    /** Why this upgrade cannot go on, as a translation key, or null if it fits. */
    public static String refusal(MachineCore core, List<MachineUpgrade> fitted, MachineUpgrade upgrade) {
        if (core != null && fitted.size() >= core.upgradeSlots()) return MSG + "upgrades_full";
        if (core != null && !core.accepts(upgrade)) return MSG + "upgrade_refused";
        for (MachineUpgrade u : fitted) {
            if (u.drive() != null && upgrade.drive() != null) return MSG + "one_drive";
            if (upgrade.unique() && u.id().equals(upgrade.id())) return MSG + "duplicate";
        }
        return core == null ? null : core.refusal(fitted, upgrade);
    }

    /** What a hand click on a chassis did. */
    public enum Fit {
        /** The part went on. */
        FITTED,
        /** The click was used for a message: wrong stage, refused part, or not a part at all. Nothing changed. */
        REFUSED,
        /** Not a chassis. */
        PASS
    }

    /**
     * Hand fits a part. Returns true if the click was used, which includes a refusal message, so true does not mean
     * the part went on. Use {@link #tryFit} to tell them apart.
     */
    public static boolean fit(BlockState state, Level level, BlockPos pos, Player player, ItemStack stack) {
        return tryFit(state, level, pos, player, stack) != Fit.PASS;
    }

    /** Hand fits a part, saying whether it went on. */
    public static Fit tryFit(BlockState state, Level level, BlockPos pos, Player player, ItemStack stack) {
        if (!(level.getBlockEntity(pos) instanceof ChassisBlockEntity be) || !(state.getBlock() instanceof ChassisBlock chassis)) return Fit.PASS;
        final ChassisStage stage = ChassisBlock.stage(state);
        final MachineCore core = core(be.core);
        final Identifier id = key(stack);

        final MachineUpgrade upgrade = upgrade(stack);
        if (upgrade != null) {
            String msg;
            if (stage.step() < ChassisStage.UPGRADES.step()) msg = stage.loose() ? stage.hint() : MSG + "upgrade_early";
            else if (stage.step() > ChassisStage.UPGRADES.step()) msg = MSG + "upgrade_late";
            else if (be.looseUpgrade != null) msg = MSG + "loose";
            else msg = refusal(core, upgrades(be.upgrades), upgrade);
            if (msg != null) {
                Players.overlay(player, Component.translatable(msg));
                return Fit.REFUSED;
            }
            be.looseUpgrade = id;
            consume(player, stack);
            be.changed();
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8f, 1.1f);
            return Fit.FITTED;
        }

        BlockState next = null;
        switch (stage) {
            case FRAME -> {
                final MachineCore c = core(stack);
                if (c != null) {
                    if (!chassis.acceptsCore(c)) {
                        Players.overlay(player, Component.translatable(MSG + "core_refused"));
                        return Fit.REFUSED;
                    }
                    be.core = id;
                    if (c.extras() != null) c.extras().fromCoreItem(stack, be);
                    next = withName(state, chassis.coreProperty(), c.name());
                }
            }
            case CORE_FIXED -> {
                if (stack.is(CONTROL_BOARDS)) {
                    be.board = id;
                    next = state;
                }
            }
            case BOARD_FIXED -> {
                final PowerPart p = PowerParts.get(stack);
                if (p != null) {
                    if (core != null && !core.acceptsPower(p)) {
                        Players.overlay(player, Component.translatable(p.voltage().fits(core.voltage()) ? MSG + "power_refused" : MSG + "power_voltage"));
                        return Fit.REFUSED;
                    }
                    be.drive = id;
                    next = state;
                }
            }
            case POWER_FIXED -> {
                final String finish = Finishes.of(stack);
                if (finish != null) {
                    if (be.looseUpgrade != null) {
                        Players.overlay(player, Component.translatable(MSG + "loose"));
                        return Fit.REFUSED;
                    }
                    if (!acceptsFinish(chassis, core, finish)) {
                        Players.overlay(player, Component.translatable(MSG + "finish_refused"));
                        return Fit.REFUSED;
                    }
                    be.panels = id;
                    next = withName(state, chassis.panelProperty(), finish);
                } else if (stack.is(WORKTOPS) && allowsNoPanel(core) && be.looseUpgrade == null) {
                    be.worktop = id;
                    consume(player, stack);
                    be.changed();
                    level.setBlock(pos, state.setValue(ChassisBlock.STEP, ChassisStage.WORKTOP_LOOSE.step()), Block.UPDATE_ALL);
                    level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8f, 0.9f);
                    return Fit.FITTED;
                }
            }
            case PANELS_FIXED -> {
                if (stack.is(WORKTOPS)) {
                    be.worktop = id;
                    next = state;
                }
            }
            default -> {
            }
        }
        if (next == null) {
            Players.overlay(player, Component.translatable(stage.hint()));
            return Fit.REFUSED;
        }
        consume(player, stack);
        be.changed();
        level.setBlock(pos, next.setValue(ChassisBlock.STEP, stage.step() + 1), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8f, 0.9f);
        return Fit.FITTED;
    }

    /** Screwdriver without sneaking: fixes the loose part or upgrade, or finishes the machine. False means PASS. */
    public static boolean screw(BlockState state, Level level, BlockPos pos, Player player) {
        if (!(level.getBlockEntity(pos) instanceof ChassisBlockEntity be)) return false;
        final ChassisStage stage = ChassisBlock.stage(state);
        if (stage == ChassisStage.UPGRADES && be.looseUpgrade != null) {
            be.upgrades.add(be.looseUpgrade);
            be.looseUpgrade = null;
            be.changed();
            final MachineCore core = core(be.core);
            Players.overlay(player, Component.translatable(MSG + "upgrade_fitted", be.upgrades.size(), core == null ? be.upgrades.size() : core.upgradeSlots()));
        } else if (stage == ChassisStage.WORKTOP_LOOSE) {
            if (!finish(state, level, pos, be, player)) return false;
        } else if (stage.loose()) {
            level.setBlock(pos, state.setValue(ChassisBlock.STEP, stage.step() + 1), Block.UPDATE_ALL);
        } else {
            Players.overlay(player, Component.translatable(stage.hint()));
            return false;
        }
        ratchet(level, pos);
        return true;
    }

    private static boolean finish(BlockState state, Level level, BlockPos pos, ChassisBlockEntity be, Player player) {
        final MachineCore core = core(be.core);
        if (core == null || !(state.getBlock() instanceof ChassisBlock chassis)) return false;
        if (core.machine() instanceof MachineBlock tall && tall.height() > 1 && !MachineBlock.roomAbove(level, pos)) {
            Players.overlay(player, Component.translatable(MSG + "needs_space"));
            return false;
        }
        BlockState next = core.machine().defaultBlockState();
        next = next.setValue(BlockStateProperties.HORIZONTAL_FACING, state.getValue(BlockStateProperties.HORIZONTAL_FACING));
        if (next.getBlock() instanceof MachineBlock mb) {
            next = withName(next, mb.tierProperty(), chassis.tier().name());
            final String panel = chassis.panelProperty() != null ? state.getValue(chassis.panelProperty()) : Finishes.NONE;
            next = withName(next, mb.panelProperty(), panel);
        }
        final Parts parts = Parts.of(be);
        be.clearParts();
        level.setBlock(pos, next, Block.UPDATE_ALL);
        if (next.getBlock() instanceof MachineBlock mb) mb.placeUpper(level, pos, next);
        if (level.getBlockEntity(pos) instanceof MachineBlockEntity m) {
            m.fromChassis(parts);
            if (m.ownable() && player != null) m.ownership().setOwner(player.getUUID());
            if (core.extras() != null) core.extras().toMachine(be, m);
        } else if (level.getBlockEntity(pos) instanceof AssembledMachine m) {
            m.fromChassis(MachineParts.of(parts), be, player);
        }
        return true;
    }

    /** Screwdriver while sneaking: takes the outermost part off and drops it above. */
    public static boolean unscrew(BlockState state, Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof ChassisBlockEntity be) || !(state.getBlock() instanceof ChassisBlock chassis)) return false;
        final ChassisStage stage = ChassisBlock.stage(state);
        Identifier part;
        ItemStack coreDrop = null;
        BlockState next = state;
        switch (stage) {
            case FRAME -> {
                return false;
            }
            case WORKTOP_LOOSE -> {
                part = be.worktop;
                be.worktop = null;
                final boolean panelled = be.panels != null || chassis.panelProperty() != null && !Finishes.NONE.equals(state.getValue(chassis.panelProperty()));
                next = state.setValue(ChassisBlock.STEP, (panelled ? ChassisStage.PANELS_FIXED : ChassisStage.POWER_FIXED).step());
            }
            case PANELS_LOOSE, PANELS_FIXED -> {
                final String finish = chassis.panelProperty() != null ? state.getValue(chassis.panelProperty()) : Finishes.NONE;
                part = be.panels != null ? be.panels : Finishes.panels(finish);
                be.panels = null;
                next = withName(state, chassis.panelProperty(), Finishes.NONE).setValue(ChassisBlock.STEP, ChassisStage.POWER_FIXED.step());
            }
            case POWER_FIXED -> {
                if (be.looseUpgrade != null) {
                    part = be.looseUpgrade;
                    be.looseUpgrade = null;
                } else if (!be.upgrades.isEmpty()) {
                    part = be.upgrades.remove(be.upgrades.size() - 1);
                } else {
                    part = be.drive;
                    be.drive = null;
                    next = state.setValue(ChassisBlock.STEP, ChassisStage.BOARD_FIXED.step());
                }
            }
            case POWER_LOOSE -> {
                part = be.drive;
                be.drive = null;
                next = state.setValue(ChassisBlock.STEP, ChassisStage.BOARD_FIXED.step());
            }
            case BOARD_LOOSE, BOARD_FIXED -> {
                part = board(be);
                be.board = null;
                next = state.setValue(ChassisBlock.STEP, ChassisStage.CORE_FIXED.step());
            }
            default -> {
                coreDrop = coreStack(be);
                part = null;
                be.core = null;
                be.clearExtraData();
                next = withName(state, chassis.coreProperty(), Finishes.NONE).setValue(ChassisBlock.STEP, ChassisStage.FRAME.step());
            }
        }
        be.changed();
        if (next != state) level.setBlock(pos, next, Block.UPDATE_ALL);
        final ItemStack drop = coreDrop != null ? coreDrop : stack(part);
        if (!drop.isEmpty()) Block.popResource(level, pos.above(), drop);
        ratchet(level, pos);
        return true;
    }

    /** The fitted core as an item, with whatever its {@link MachineExtras#toCoreItem} puts back on it. */
    static ItemStack coreStack(ChassisBlockEntity be) {
        final ItemStack s = stack(be.core);
        final MachineCore c = core(be.core);
        if (!s.isEmpty() && c != null && c.extras() != null) c.extras().toCoreItem(be, s);
        return s;
    }

    /** Turns a finished machine back into its chassis at the panels-fixed stage. The worktop pops off; contents spill. */
    public static boolean disassemble(Level level, BlockPos pos, MachineBlockEntity machine) {
        final BlockState old = level.getBlockState(pos);
        final String tier = old.getBlock() instanceof MachineBlock mb ? mb.tier(old).name() : null;
        final ChassisBlock chassis = ChassisBlock.forMachine(old.getBlock(), tier);
        final MachineCore core = machine.core();
        if (chassis == null || core == null) return false;
        final String panel = machine.panel();
        final Identifier worktop = machine.worktop();
        final Parts parts = machine.toParts();
        machine.dropContents();
        BlockState next = chassis.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, old.getValue(BlockStateProperties.HORIZONTAL_FACING));
        next = withName(next, chassis.coreProperty(), core.name());
        next = withName(next, chassis.panelProperty(), panel);
        final boolean panelled = parts.panels != null || !Finishes.NONE.equals(panel);
        next = next.setValue(ChassisBlock.STEP, (panelled ? ChassisStage.PANELS_FIXED : ChassisStage.POWER_FIXED).step());
        if (old.getBlock() instanceof MachineBlock mb) mb.removeUpper(level, pos);
        level.setBlock(pos, next, Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof ChassisBlockEntity be) {
            parts.applyTo(be);
            if (core.extras() != null) core.extras().toChassis(machine, be);
            be.changed();
        }
        final ItemStack top = stack(worktop);
        if (!top.isEmpty()) Block.popResource(level, pos.above(), top);
        ratchet(level, pos);
        return true;
    }

    /** Every part fitted to a chassis, as item stacks, for its drops. */
    public static List<ItemStack> parts(BlockState state, ChassisBlockEntity be) {
        final List<ItemStack> out = new ArrayList<>();
        final ChassisStage stage = ChassisBlock.stage(state);
        final ItemStack coreItem = coreStack(be);
        if (!coreItem.isEmpty()) out.add(coreItem);
        if (stage.step() >= ChassisStage.BOARD_LOOSE.step()) add(out, board(be));
        add(out, be.drive);
        for (Identifier u : be.upgrades()) add(out, u);
        if (be.panels != null) add(out, be.panels);
        else if (state.getBlock() instanceof ChassisBlock c && c.panelProperty() != null) add(out, Finishes.panels(state.getValue(c.panelProperty())));
        add(out, be.worktop);
        return out;
    }

    private static Identifier board(ChassisBlockEntity be) {
        return be.board != null ? be.board : CoreParts.CONTROL_BOARD.id();
    }

    private static void add(List<ItemStack> out, Identifier id) {
        final ItemStack s = stack(id);
        if (!s.isEmpty()) out.add(s);
    }

    static ItemStack stack(Identifier id) {
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return ItemStack.EMPTY;
        //? if >=26.1 {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(id));
        //?} else {
        /*return new ItemStack(BuiltInRegistries.ITEM.get(id));
        *///?}
    }

    private static List<MachineUpgrade> upgrades(List<Identifier> ids) {
        final List<MachineUpgrade> out = new ArrayList<>();
        for (Identifier id : ids) {
            final MachineUpgrade u = upgrade(id);
            if (u != null) out.add(u);
        }
        return out;
    }

    private static boolean acceptsFinish(ChassisBlock chassis, MachineCore core, String finish) {
        if (Finishes.NONE.equals(finish) || !chassis.panelValues().contains(finish)) return false;
        return core == null || !(core.machine() instanceof MachineBlock mb) || mb.acceptsPanel(finish);
    }

    private static boolean allowsNoPanel(MachineCore core) {
        return core != null && core.machine() instanceof MachineBlock mb && mb.allowsNoPanel();
    }

    private static BlockState withName(BlockState state, Property<String> property, String value) {
        if (property == null || !state.hasProperty(property) || !property.getPossibleValues().contains(value)) return state;
        return state.setValue(property, value);
    }

    private static Identifier key(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem());
    }

    private static void consume(Player player, ItemStack stack) {
        if (!player.getAbilities().instabuild) stack.shrink(1);
    }

    /** Simple Machines' screwdriver sound. */
    public static void ratchet(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.BLOCKS, 0.6f, 1.2f);
        //? if >=1.21 {
        level.playSound(null, pos, SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), SoundSource.BLOCKS, 0.5f, 1.6f);
        //?} else {
        /*level.playSound(null, pos, SoundEvents.CROSSBOW_LOADING_MIDDLE, SoundSource.BLOCKS, 0.5f, 1.6f);
        *///?}
    }
}
