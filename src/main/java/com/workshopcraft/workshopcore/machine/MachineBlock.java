package com.workshopcraft.workshopcore.machine;

import com.mojang.serialization.MapCodec;
import com.workshopcraft.workshopcore.compat.CompatEntityBlock;
import com.workshopcraft.workshopcore.machine.internal.NameProperty;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Block for a finished machine backed by a {@link WorkBlockEntity}. Block state: facing, lit, and when the builder
 * lists them, tier and panel, plus any extra properties. Empty hand cranks a crank drive; sneaking with an empty
 * hand, or any other drive, opens the menu. Mined with the right tool it drops itself through its loot table,
 * keeping its parts (see the README loot template); contents spill.
 */
public class MachineBlock extends CompatEntityBlock {
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty LIT = BlockStateProperties.LIT;
    private static final ThreadLocal<Builder> PENDING = new ThreadLocal<>();

    private final Supplier<? extends BlockEntityType<? extends WorkBlockEntity>> type;
    private final List<ChassisTier> tiers;
    private final NameProperty tierProperty;
    private final NameProperty panelProperty;
    private final String onlyPanel;
    private final boolean allowNoPanel;
    private final Identifier defaultWorktop;

    protected MachineBlock(Builder b, Properties properties) {
        super(pending(b, properties));
        PENDING.remove();
        this.type = b.type;
        this.tiers = List.copyOf(b.tiers);
        this.tierProperty = b.tierProperty;
        this.panelProperty = b.panelProperty;
        this.onlyPanel = b.onlyPanel;
        this.allowNoPanel = b.allowNoPanel;
        this.defaultWorktop = b.defaultWorktop;
        BlockState s = stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(LIT, false);
        if (tierProperty != null) s = s.setValue(tierProperty, tierProperty.getPossibleValues().get(0));
        if (panelProperty != null) s = s.setValue(panelProperty, panelProperty.getPossibleValues().get(0));
        registerDefaultState(s);
    }

    private static Properties pending(Builder b, Properties properties) {
        PENDING.set(b);
        final int light = b.light;
        return light > 0 ? properties.lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? light : 0) : properties;
    }

    public static Builder builder(Supplier<? extends BlockEntityType<? extends WorkBlockEntity>> type) {
        return new Builder(type);
    }

    public NameProperty tierProperty() {
        return tierProperty;
    }

    public NameProperty panelProperty() {
        return panelProperty;
    }

    /** True if this machine can be finished without panels (panel "none"). */
    public boolean allowsNoPanel() {
        return allowNoPanel;
    }

    /** Worktop id used when a machine has none saved, or null. */
    public Identifier defaultWorktop() {
        return defaultWorktop;
    }

    /** The tier for a state, from the tier property, else the first listed tier, else {@link ChassisTier#BASIC}. */
    public ChassisTier tier(BlockState state) {
        if (tierProperty != null && state.hasProperty(tierProperty)) {
            final String name = state.getValue(tierProperty);
            for (ChassisTier t : tiers) if (t.name().equals(name)) return t;
        }
        return tiers.isEmpty() ? ChassisTier.BASIC : tiers.get(0);
    }

    /** Whether this machine can show a finish. */
    public boolean acceptsPanel(String finish) {
        return panelProperty != null ? panelProperty.allows(finish) : onlyPanel.equals(finish);
    }

    /** The panel finish for a state, or "none". */
    public String panel(BlockState state) {
        return panelProperty != null && state.hasProperty(panelProperty) ? state.getValue(panelProperty) : onlyPanel;
    }

    //? if <26.3 {
    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return MapCodec.unit(this);
    }
    //?}

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, LIT);
        final Builder b = PENDING.get();
        if (b == null) throw new IllegalStateException("Create machine blocks with MachineBlock.builder(...)");
        if (b.tierProperty != null) builder.add(b.tierProperty);
        if (b.panelProperty != null) builder.add(b.panelProperty);
        for (Property<?> p : b.extra) builder.add(p);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    //? if >=26.1 {
    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof WorkBlockEntity m ? m.comparatorSignal() : 0;
    }
    //?} else {
    /*@Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof WorkBlockEntity m ? m.comparatorSignal() : 0;
    }
    *///?}

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return type.get().create(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> t) {
        if (level.isClientSide()) return null;
        return (l, p, s, be) -> {
            if (be instanceof WorkBlockEntity m) m.tick((ServerLevel) l);
        };
    }

    //? if >=1.21 && <1.21.2 {
    /*@Override
    protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return net.minecraft.world.level.block.RenderShape.MODEL;
    }
    *///?}

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof WorkBlockEntity m)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!player.isShiftKeyDown() && m.crank(player)) return InteractionResult.SUCCESS;
        player.openMenu(m);
        return InteractionResult.SUCCESS;
    }

    public static final class Builder {
        private final Supplier<? extends BlockEntityType<? extends WorkBlockEntity>> type;
        private final List<ChassisTier> tiers = new ArrayList<>();
        private final List<Property<?>> extra = new ArrayList<>();
        private NameProperty tierProperty;
        private NameProperty panelProperty;
        private String onlyPanel = Finishes.NONE;
        private List<String> finishes;
        private boolean allowNoPanel;
        private Identifier defaultWorktop;
        private int light = 13;

        private Builder(Supplier<? extends BlockEntityType<? extends WorkBlockEntity>> type) {
            this.type = type;
        }

        /** Tiers this machine comes in, matching its chassis blocks. Adds the "tier" property when there is more than one. */
        public Builder tiers(ChassisTier... tiers) {
            this.tiers.clear();
            this.tiers.addAll(List.of(tiers));
            final List<String> names = new ArrayList<>();
            for (ChassisTier t : tiers) names.add(t.name());
            this.tierProperty = names.size() > 1 ? new NameProperty("tier", names) : null;
            return this;
        }

        /** Panel finishes this machine shows. Adds the "panel" property. */
        public Builder finishes(List<String> names) {
            this.finishes = List.copyOf(names);
            return this;
        }

        public Builder finishes(String... names) {
            return finishes(List.of(names));
        }

        /** Lets the machine be finished without panels; adds "none" to the panel values. */
        public Builder allowNoPanel() {
            this.allowNoPanel = true;
            return this;
        }

        public Builder defaultWorktop(Identifier worktop) {
            this.defaultWorktop = worktop;
            return this;
        }

        /** Light level while lit, 0 for none. Default 13. */
        public Builder light(int level) {
            this.light = level;
            return this;
        }

        /** Extra block state properties, e.g. a battery gauge. The first value is the default. */
        public Builder extraProperties(Property<?>... properties) {
            extra.addAll(List.of(properties));
            return this;
        }

        private void prepare() {
            final List<String> values = new ArrayList<>();
            if (allowNoPanel) values.add(Finishes.NONE);
            if (finishes != null) for (String f : finishes) if (!Finishes.NONE.equals(f)) values.add(f);
            onlyPanel = values.size() == 1 ? values.get(0) : Finishes.NONE;
            panelProperty = values.size() > 1 ? new NameProperty("panel", values) : null;
        }

        public MachineBlock build(Properties properties) {
            prepare();
            return new MachineBlock(this, properties);
        }

        /** For subclasses: pass the builder to your constructor's super(builder, properties). */
        public <B extends MachineBlock> B build(java.util.function.BiFunction<Builder, Properties, B> factory, Properties properties) {
            prepare();
            return factory.apply(this, properties);
        }
    }
}
