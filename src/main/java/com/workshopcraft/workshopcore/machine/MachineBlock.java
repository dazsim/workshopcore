package com.workshopcraft.workshopcore.machine;

import com.mojang.serialization.MapCodec;
import com.workshopcraft.workshopcore.compat.CompatEntityBlock;
import com.workshopcraft.workshopcore.compat.Interactions;
import com.workshopcraft.workshopcore.compat.Players;
import com.workshopcraft.workshopcore.dolly.Dollies;
import com.workshopcraft.workshopcore.machine.internal.NameProperty;
import com.workshopcraft.workshopcore.screwdriver.ScrewdriverContext;
import com.workshopcraft.workshopcore.screwdriver.ScrewdriverResult;
import com.workshopcraft.workshopcore.screwdriver.ScrewdriverTarget;
import com.workshopcraft.workshopcore.screwdriver.Screwdrivers;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
//? if >=26.1 {
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
//?} else {
/*import net.minecraft.world.level.LevelAccessor;
*///?}

/**
 * Block for a finished machine backed by a {@link MachineBlockEntity}. Block state: facing, lit, and when the builder
 * lists them, tier, panel and half (height 2), plus any extra properties. Empty hand cranks a crank drive (a fully
 * wound crank says so) and otherwise opens the menu; sneaking runs the machine's sneak action, then opens the menu.
 * Mined with the right tool it drops itself through its loot table (see {@link MachineLoot}); contents spill.
 */
public class MachineBlock extends CompatEntityBlock implements ScrewdriverTarget {
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty LIT = BlockStateProperties.LIT;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    private static final ThreadLocal<Builder> PENDING = new ThreadLocal<>();

    private final Supplier<? extends BlockEntityType<? extends MachineBlockEntity>> type;
    private final List<ChassisTier> tiers;
    private final NameProperty tierProperty;
    private final NameProperty panelProperty;
    private final String onlyPanel;
    private final boolean allowNoPanel;
    private final Identifier defaultWorktop;
    private final int height;
    private final boolean owned;
    private final boolean menuFirst;
    private final boolean particles;
    private final List<MachineInteraction> interactions;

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
        this.height = b.height;
        this.owned = b.owned;
        this.menuFirst = b.menuFirst;
        this.particles = b.particles;
        this.interactions = List.copyOf(b.interactions);
        BlockState s = stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(LIT, false);
        if (tierProperty != null) s = s.setValue(tierProperty, tierProperty.getPossibleValues().get(0));
        if (panelProperty != null) s = s.setValue(panelProperty, panelProperty.getPossibleValues().get(0));
        if (height > 1) s = s.setValue(HALF, DoubleBlockHalf.LOWER);
        registerDefaultState(s);
    }

    private static Properties pending(Builder b, Properties properties) {
        PENDING.set(b);
        final int light = b.light;
        if (b.height > 1) {
            //? if >=26.3 {
            /*properties = properties.pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE);
            *///?} else {
            properties = properties.pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK);
            //?}
        }
        return light > 0 ? properties.lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? light : 0) : properties;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!particles || isUpper(state) || !state.getValue(LIT)) return;
        final double x = pos.getX() + 0.5, y = pos.getY(), z = pos.getZ() + 0.5;
        if (random.nextDouble() < 0.1) {
            level.playLocalSound(x, y, z, net.minecraft.sounds.SoundEvents.FURNACE_FIRE_CRACKLE, net.minecraft.sounds.SoundSource.BLOCKS, 1.0f, 1.0f, false);
        }
        final Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        final double side = random.nextDouble() * 0.6 - 0.3;
        final double dx = facing.getAxis() == Direction.Axis.X ? facing.getStepX() * 0.52 : side;
        final double dz = facing.getAxis() == Direction.Axis.Z ? facing.getStepZ() * 0.52 : side;
        final double dy = random.nextDouble() * 6.0 / 16.0;
        level.addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, x + dx, y + dy, z + dz, 0.0, 0.0, 0.0);
        level.addParticle(net.minecraft.core.particles.ParticleTypes.FLAME, x + dx, y + dy, z + dz, 0.0, 0.0, 0.0);
    }

    public static Builder builder(Supplier<? extends BlockEntityType<? extends MachineBlockEntity>> type) {
        return new Builder(type);
    }

    /** The "tier" property, or null when the machine has one tier or none. */
    public Property<String> tierProperty() {
        return tierProperty;
    }

    /** The "panel" property, or null when the machine has one finish or none. */
    public Property<String> panelProperty() {
        return panelProperty;
    }

    public List<ChassisTier> tiers() {
        return tiers;
    }

    /** True if the machine lists this tier, or lists no tiers. */
    public boolean hasTier(String name) {
        if (tiers.isEmpty()) return true;
        for (ChassisTier t : tiers) if (t.name().equals(name)) return true;
        return false;
    }

    /** True if this machine can be finished without panels (panel "none"). */
    public boolean allowsNoPanel() {
        return allowNoPanel;
    }

    /** Worktop id used when a machine has none saved, or null. */
    public Identifier defaultWorktop() {
        return defaultWorktop;
    }

    /** 1, or 2 for a machine with a dummy upper half. */
    public int height() {
        return height;
    }

    public boolean owned() {
        return owned;
    }

    public List<MachineInteraction> interactions() {
        return interactions;
    }

    /** Properties a loot table should copy to the item ("tier", "panel" when present), for {@link MachineLoot}. */
    public List<String> lootProperties() {
        final List<String> out = new ArrayList<>();
        if (tierProperty != null) out.add("tier");
        if (panelProperty != null) out.add("panel");
        return out;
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

    public boolean isUpper(BlockState state) {
        return height > 1 && state.hasProperty(HALF) && state.getValue(HALF) == DoubleBlockHalf.UPPER;
    }

    /** The position of the block entity half. */
    public BlockPos base(BlockState state, BlockPos pos) {
        return isUpper(state) ? pos.below() : pos;
    }

    /**
     * The loot tool for state as vanilla decides drops: null unless it requires the correct tool, else "pickaxe",
     * "axe", "shovel" or "hoe" from its mineable tag. Tags must be loaded (data generation or a running server).
     */
    public static String lootTool(BlockState state) {
        if (!state.requiresCorrectToolForDrops()) return null;
        if (state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE)) return "pickaxe";
        if (state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE)) return "axe";
        if (state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_SHOVEL)) return "shovel";
        if (state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_HOE)) return "hoe";
        return null;
    }

    /** True if a 2-high machine at pos has room for its upper half: inside the build height and replaceable. */
    public static boolean roomAbove(Level level, BlockPos pos) {
        //? if >=1.21.2 {
        final int maxY = level.getMaxY();
        //?} else {
        /*final int maxY = level.getMaxBuildHeight() - 1;
        *///?}
        return pos.getY() < maxY && level.getBlockState(pos.above()).canBeReplaced();
    }

    /** Puts the upper half above a placed lower half. */
    public void placeUpper(Level level, BlockPos pos, BlockState lower) {
        if (height > 1) level.setBlock(pos.above(), lower.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    /** Copies the lower half's state (facing, lit, tier, panel) to the upper half. */
    public void syncUpper(Level level, BlockPos pos, BlockState lower) {
        final BlockState up = level.getBlockState(pos.above());
        if (height > 1 && up.is(this)) level.setBlock(pos.above(), lower.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
    }

    /** Removes the upper half quietly, before the lower half is replaced. */
    public void removeUpper(Level level, BlockPos pos) {
        final BlockState up = level.getBlockState(pos.above());
        if (height > 1 && up.is(this) && isUpper(up)) level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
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
        if (b.height > 1) builder.add(HALF);
        for (Property<?> p : b.extra) builder.add(p);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (height > 1) {
            final BlockPos pos = ctx.getClickedPos();
            //? if >=1.21.2 {
            final int maxY = ctx.getLevel().getMaxY();
            //?} else {
            /*final int maxY = ctx.getLevel().getMaxBuildHeight() - 1;
            *///?}
            if (pos.getY() >= maxY || !ctx.getLevel().getBlockState(pos.above()).canBeReplaced(ctx)) return null;
        }
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide()) return;
        placeUpper(level, pos, state);
        if (level.getBlockEntity(pos) instanceof MachineBlockEntity m) {
            if (owned && placer instanceof Player p) m.ownership().setOwner(p.getUUID());
            m.setOutputs(m.defaultOutputs(state));
        }
    }

    //? if >=26.1 {
    @Override
    public BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (halfGone(state, dir, neighbor)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, dir, neighborPos, neighbor, random);
    }
    //?} else {
    /*@Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (halfGone(state, dir, neighbor)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }
    *///?}

    //? if >=1.20.3 {
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        breakLowerFromUpper(level, pos, state, player);
        return super.playerWillDestroy(level, pos, state, player);
    }
    //?} else {
    /*@Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        breakLowerFromUpper(level, pos, state, player);
        super.playerWillDestroy(level, pos, state, player);
    }
    *///?}

    /** Breaking the upper half breaks the lower one as the player would: its loot with the player's tool, none in creative. */
    private void breakLowerFromUpper(Level level, BlockPos pos, BlockState state, Player player) {
        if (level.isClientSide() || !isUpper(state)) return;
        final BlockPos low = pos.below();
        final BlockState lower = level.getBlockState(low);
        if (!lower.is(this) || isUpper(lower)) return;
        if (!player.isCreative()) Block.dropResources(lower, level, low, level.getBlockEntity(low), player, player.getMainHandItem());
        level.setBlock(low, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        level.levelEvent(player, 2001, low, Block.getId(lower));
    }

    private boolean halfGone(BlockState state, Direction dir, BlockState neighbor) {
        if (height < 2 || dir.getAxis() != Direction.Axis.Y || !state.hasProperty(HALF)) return false;
        final boolean upper = state.getValue(HALF) == DoubleBlockHalf.UPPER;
        if ((dir == Direction.DOWN) != upper) return false;
        return !neighbor.is(this) || neighbor.getValue(HALF) == state.getValue(HALF);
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
        return level.getBlockEntity(base(state, pos)) instanceof MachineBlockEntity m ? m.comparatorSignal() : 0;
    }
    //?} else {
    /*@Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(base(state, pos)) instanceof MachineBlockEntity m ? m.comparatorSignal() : 0;
    }
    *///?}

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isUpper(state) ? null : type.get().create(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> t) {
        if (level.isClientSide() || isUpper(state)) return null;
        return (l, p, s, be) -> {
            if (be instanceof MachineBlockEntity m) m.tick((ServerLevel) l);
        };
    }

    //? if >=1.21 && <1.21.2 {
    /*@Override
    protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return net.minecraft.world.level.block.RenderShape.MODEL;
    }
    *///?}

    @Override
    public ScrewdriverResult useScrewdriver(ScrewdriverContext ctx) {
        if (ctx.level().getBlockEntity(base(ctx.state(), ctx.pos())) instanceof MachineBlockEntity m) return m.useScrewdriver(ctx);
        return ScrewdriverResult.PASS;
    }

    //? if >=1.20.5 && <1.21.2 {
    /*@Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return Interactions.item(useItem(stack, state, level, pos, player, hand));
    }
    *///?} else {
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return useItem(stack, state, level, pos, player, hand);
    }
    //?}

    private InteractionResult useItem(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand) {
        if (Dollies.isDolly(stack)) return InteractionResult.PASS;
        if (Screwdrivers.isScrewdriver(stack)) return Interactions.TRY_WITH_EMPTY_HAND;
        if (!(level.getBlockEntity(base(state, pos)) instanceof MachineBlockEntity m)) return Interactions.TRY_WITH_EMPTY_HAND;
        final FluidAccess tanks = m.tankAccess();
        if (tanks != null && FluidTanks.isContainer(stack)) {
            if (FluidTanks.useItem(level, pos, player, hand, tanks)) return InteractionResult.SUCCESS;
            return InteractionResult.PASS;
        }
        if (interactions.isEmpty()) return Interactions.TRY_WITH_EMPTY_HAND;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        for (MachineInteraction i : interactions) if (i.useItem(m, player, hand, stack)) return InteractionResult.SUCCESS;
        return Interactions.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(base(state, pos)) instanceof MachineBlockEntity m)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown()) {
            if (!menuFirst || !m.canOpen(player)) for (MachineInteraction i : interactions) if (i.sneakEmptyHand(m, player)) return InteractionResult.SUCCESS;
        } else if (m.drive().handlesEmptyHand()) {
            if (!m.canOpen(player)) {
                Players.overlay(player, Component.translatable("message.workshopcore.machine.locked"));
                return InteractionResult.SUCCESS;
            }
            if (!m.crank(player)) Players.overlay(player, Component.translatable("message.workshopcore.machine.wound"));
            return InteractionResult.SUCCESS;
        }
        openMenu(m, player);
        return InteractionResult.SUCCESS;
    }

    /** Opens the machine's menu unless it is private to someone else. */
    public static void openMenu(MachineBlockEntity m, Player player) {
        if (!m.canOpen(player)) {
            Players.overlay(player, Component.translatable("message.workshopcore.machine.locked"));
            return;
        }
        player.openMenu(m);
    }

    public static final class Builder {
        private final Supplier<? extends BlockEntityType<? extends MachineBlockEntity>> type;
        private final List<ChassisTier> tiers = new ArrayList<>();
        private final List<Property<?>> extra = new ArrayList<>();
        private final List<MachineInteraction> interactions = new ArrayList<>();
        private NameProperty tierProperty;
        private NameProperty panelProperty;
        private String onlyPanel = Finishes.NONE;
        private List<String> finishes;
        private boolean allowNoPanel;
        private Identifier defaultWorktop;
        private int light = 13;
        private int height = 1;
        private boolean owned;
        private boolean menuFirst;
        private boolean particles;

        private Builder(Supplier<? extends BlockEntityType<? extends MachineBlockEntity>> type) {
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

        /** 2 adds a dummy upper half ("half" property): one drop, needs the space above to finish or place. */
        public Builder height(int blocks) {
            if (blocks < 1 || blocks > 2) throw new IllegalArgumentException("height must be 1 or 2");
            this.height = blocks;
            return this;
        }

        /** Records the placer or builder as owner; the owner's screwdriver click toggles private. */
        public Builder owned() {
            this.owned = true;
            return this;
        }

        /** Sneak + empty hand opens the menu before the machine's own sneak actions. */
        public Builder menuFirst() {
            this.menuFirst = true;
            return this;
        }

        /** Furnace flame, smoke and crackle on the front while lit (Simple Machines' standalone machines). Off by default, as on chassis machines. */
        public Builder particles() {
            this.particles = true;
            return this;
        }

        /** Adds a click handler; handlers run in the order added, before Core's defaults. */
        public Builder interaction(MachineInteraction interaction) {
            interactions.add(interaction);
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
