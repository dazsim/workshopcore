package com.workshopcraft.workshopcore.machine;

import com.mojang.serialization.MapCodec;
import com.workshopcraft.workshopcore.compat.CompatEntityBlock;
import com.workshopcraft.workshopcore.compat.Interactions;
import com.workshopcraft.workshopcore.machine.internal.NameProperty;
import com.workshopcraft.workshopcore.screwdriver.ScrewdriverContext;
import com.workshopcraft.workshopcore.screwdriver.ScrewdriverResult;
import com.workshopcraft.workshopcore.screwdriver.ScrewdriverTarget;
import com.workshopcraft.workshopcore.screwdriver.Screwdrivers;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Machine frame. Block state: facing, step 0..9 ({@link ChassisStage}), and when the builder lists them, core (the
 * fitted core's name or "none") and panel (finish or "none"). Mined with the right tool it drops itself plus every
 * fitted part; give it a plain self-drop loot table.
 */
public class ChassisBlock extends CompatEntityBlock implements ScrewdriverTarget {
    public static final IntegerProperty STEP = IntegerProperty.create("step", 0, ChassisStage.MAX_STEP);
    private static final ThreadLocal<Builder> PENDING = new ThreadLocal<>();
    private static final List<ChassisBlock> ALL = new CopyOnWriteArrayList<>();

    private final ChassisTier tier;
    private final Supplier<? extends BlockEntityType<? extends ChassisBlockEntity>> type;
    private final NameProperty coreProperty;
    private final NameProperty panelProperty;

    protected ChassisBlock(Builder b, Properties properties) {
        super(pending(b, properties));
        PENDING.remove();
        this.tier = b.tier;
        this.type = b.type;
        this.coreProperty = b.coreProperty;
        this.panelProperty = b.panelProperty;
        BlockState s = stateDefinition.any().setValue(STEP, 0).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        if (coreProperty != null) s = s.setValue(coreProperty, Finishes.NONE);
        if (panelProperty != null) s = s.setValue(panelProperty, Finishes.NONE);
        registerDefaultState(s);
        ALL.add(this);
    }

    private static Properties pending(Builder b, Properties properties) {
        PENDING.set(b);
        return properties;
    }

    public static Builder builder(ChassisTier tier, Supplier<? extends BlockEntityType<? extends ChassisBlockEntity>> type) {
        return new Builder(tier, type);
    }

    public ChassisTier tier() {
        return tier;
    }

    /** The "core" property, or null when this chassis does not show its core. */
    public Property<String> coreProperty() {
        return coreProperty;
    }

    /** The "panel" property, or null when this chassis does not show panels. */
    public Property<String> panelProperty() {
        return panelProperty;
    }

    /** Core names this chassis shows, "none" first; empty when it lists no cores. */
    public List<String> coreValues() {
        return coreProperty == null ? List.of() : coreProperty.getPossibleValues();
    }

    /** Finishes this chassis shows, "none" first; empty when it lists none. */
    public List<String> panelValues() {
        return panelProperty == null ? List.of() : panelProperty.getPossibleValues();
    }

    /**
     * Whether a core may go on. With {@link Builder#cores} only the listed cores fit. Without, the core's machine must
     * come from the same mod as this chassis and, when it lists tiers, include this chassis' tier.
     */
    public boolean acceptsCore(MachineCore core) {
        if (coreProperty != null) return coreProperty.allows(core.name());
        final Block machine = core.machine();
        if (!BuiltInRegistries.BLOCK.getKey(machine).getNamespace().equals(BuiltInRegistries.BLOCK.getKey(this).getNamespace())) return false;
        return !(machine instanceof MachineBlock mb) || mb.hasTier(tier.name());
    }

    public static ChassisStage stage(BlockState state) {
        return ChassisStage.of(state.getValue(STEP));
    }

    /** The chassis a machine block goes back to: same namespace, same tier name. */
    public static ChassisBlock forMachine(Block machine, String tierName) {
        final String ns = BuiltInRegistries.BLOCK.getKey(machine).getNamespace();
        ChassisBlock any = null;
        for (ChassisBlock c : ALL) {
            if (!BuiltInRegistries.BLOCK.getKey(c).getNamespace().equals(ns)) continue;
            if (tierName == null || c.tier.name().equals(tierName)) return c;
            if (any == null) any = c;
        }
        return tierName == null ? any : null;
    }

    //? if <26.3 {
    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return MapCodec.unit(this);
    }
    //?}

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STEP, BlockStateProperties.HORIZONTAL_FACING);
        final Builder b = PENDING.get();
        if (b == null) throw new IllegalStateException("Create chassis blocks with ChassisBlock.builder(...)");
        if (b.coreProperty != null) builder.add(b.coreProperty);
        if (b.panelProperty != null) builder.add(b.panelProperty);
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
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return type.get().create(pos, state);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        final List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof ChassisBlockEntity be) {
            drops.addAll(Assembly.parts(state, be));
        }
        return drops;
    }

    //? if >=1.21 && <1.21.2 {
    /*@Override
    protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return net.minecraft.world.level.block.RenderShape.MODEL;
    }
    *///?}

    //? if >=1.20.5 && <1.21.2 {
    /*@Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return Interactions.item(fitPart(stack, state, level, pos, player));
    }
    *///?} else {
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return fitPart(stack, state, level, pos, player);
    }
    //?}

    private InteractionResult fitPart(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
        if (Screwdrivers.isScrewdriver(stack) || !Assembly.isPart(stack)) return Interactions.TRY_WITH_EMPTY_HAND;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        return Assembly.fit(state, level, pos, player, stack) ? InteractionResult.SUCCESS : Interactions.TRY_WITH_EMPTY_HAND;
    }

    @Override
    public ScrewdriverResult useScrewdriver(ScrewdriverContext ctx) {
        if (ctx.level().isClientSide()) return ScrewdriverResult.SUCCESS;
        final boolean done = ctx.player().isShiftKeyDown()
                ? Assembly.unscrew(ctx.state(), ctx.level(), ctx.pos())
                : Assembly.screw(ctx.state(), ctx.level(), ctx.pos(), ctx.player());
        return done ? ScrewdriverResult.SUCCESS : ScrewdriverResult.PASS;
    }

    public static final class Builder {
        private final ChassisTier tier;
        private final Supplier<? extends BlockEntityType<? extends ChassisBlockEntity>> type;
        private NameProperty coreProperty;
        private NameProperty panelProperty;

        private Builder(ChassisTier tier, Supplier<? extends BlockEntityType<? extends ChassisBlockEntity>> type) {
            this.tier = tier;
            this.type = type;
        }

        /** Core names shown in the "core" property; "none" is added first. */
        public Builder cores(List<String> names) {
            this.coreProperty = withNone("core", names);
            return this;
        }

        public Builder cores(String... names) {
            return cores(List.of(names));
        }

        /** Finish names shown in the "panel" property; "none" is added first. */
        public Builder finishes(List<String> names) {
            this.panelProperty = withNone("panel", names);
            return this;
        }

        public Builder finishes(String... names) {
            return finishes(List.of(names));
        }

        public ChassisBlock build(Properties properties) {
            return new ChassisBlock(this, properties);
        }

        /** For subclasses: pass the builder to your constructor's super(builder, properties). */
        public <B extends ChassisBlock> B build(java.util.function.BiFunction<Builder, Properties, B> factory, Properties properties) {
            return factory.apply(this, properties);
        }

        private static NameProperty withNone(String name, List<String> values) {
            final List<String> all = new ArrayList<>();
            all.add(Finishes.NONE);
            for (String v : values) if (!Finishes.NONE.equals(v)) all.add(v);
            return new NameProperty(name, all);
        }
    }
}
