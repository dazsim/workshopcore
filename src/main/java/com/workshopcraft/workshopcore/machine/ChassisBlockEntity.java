package com.workshopcraft.workshopcore.machine;

import com.workshopcraft.workshopcore.compat.CompatBlockEntity;
import com.workshopcraft.workshopcore.compat.ValueInput;
import com.workshopcraft.workshopcore.compat.ValueOutput;
import com.workshopcraft.workshopcore.machine.internal.Layout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Parts on a {@link ChassisBlock}, saved in Simple Machines' layout: worktop, upgrades (comma separated ids),
 * loose_upgrade, plus Core's core, board, drive, energy (only with keepEnergyOnDisassemble) and wc_layout. Panels live in the block state. Synced to clients.
 */
public class ChassisBlockEntity extends CompatBlockEntity {
    Identifier core;
    Identifier board;
    Identifier drive;
    Identifier worktop;
    Identifier panels;
    Identifier looseUpgrade;
    int energy;
    final List<Identifier> upgrades = new ArrayList<>();
    private CompoundTag extra = new CompoundTag();

    public ChassisBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public Identifier core() {
        return core;
    }

    public Identifier board() {
        return board;
    }

    /** The fitted power part's item id, or null. */
    public Identifier drive() {
        return drive;
    }

    /** The panels item fitted, or null. */
    public Identifier panels() {
        return panels;
    }

    public Identifier worktop() {
        return worktop;
    }

    /** Fixed upgrades in fitting order, then the loose one if any. */
    public List<Identifier> upgrades() {
        if (looseUpgrade == null) return Collections.unmodifiableList(upgrades);
        final List<Identifier> out = new ArrayList<>(upgrades);
        out.add(looseUpgrade);
        return out;
    }

    public Identifier looseUpgrade() {
        return looseUpgrade;
    }

    /** Energy kept from a disassembled machine whose core keeps it, else 0. */
    public int energy() {
        return energy;
    }

    /** Free data for {@link MachineExtras}, saved as "extra". */
    public CompoundTag extraData() {
        return extra;
    }

    public void clearExtraData() {
        extra = new CompoundTag();
    }

    /** The parts fitted so far. A loose upgrade is not included. */
    public MachineParts parts() {
        return MachineParts.of(Parts.of(this));
    }

    void clearParts() {
        core = board = drive = worktop = panels = looseUpgrade = null;
        energy = 0;
        upgrades.clear();
    }

    void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    protected String bareNamespace() {
        return BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(getType()).getNamespace();
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        final String ns = bareNamespace();
        core = Layout.id(in.getStringOr("core", ""), ns);
        board = Layout.id(in.getStringOr("board", ""), ns);
        drive = Layout.id(in.getStringOr("drive", ""), ns);
        worktop = Layout.id(in.getStringOr("worktop", ""), ns);
        panels = Layout.id(in.getStringOr("panels", ""), ns);
        looseUpgrade = Layout.id(in.getStringOr("loose_upgrade", ""), ns);
        upgrades.clear();
        upgrades.addAll(Layout.ids(in.getStringOr("upgrades", ""), ns));
        energy = in.getIntOr("energy", 0);
        extra = in.read("extra", CompoundTag.CODEC).map(CompoundTag::copy).orElseGet(CompoundTag::new);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        out.putInt(Layout.KEY, Layout.CURRENT);
        out.putString("worktop", Layout.str(worktop));
        out.putString("panels", Layout.str(panels));
        out.putString("upgrades", Layout.join(upgrades));
        out.putString("loose_upgrade", Layout.str(looseUpgrade));
        out.putString("core", Layout.str(core));
        out.putString("board", Layout.str(board));
        out.putString("drive", Layout.str(drive));
        if (energy > 0) out.putInt("energy", energy);
        if (!extra.isEmpty()) out.store("extra", CompoundTag.CODEC, extra);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }
}
