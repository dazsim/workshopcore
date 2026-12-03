package com.workshopcraft.workshopcore.material;

import com.workshopcraft.workshopcore.CoreFeatures;
import com.workshopcraft.workshopcore.Ids;
import com.workshopcraft.workshopcore.WorkshopCore;
import com.workshopcraft.workshopcore.machine.internal.CoreContent;
import com.workshopcraft.workshopcore.machine.internal.FeatureState;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;

/** Feature-gated uranium set and salt item. Not API; use the item and block registries. */
public final class CoreMaterials {
    public static final Identifier URANIUM_ORE_ID = id("uranium_ore");
    public static final Identifier DEEPSLATE_URANIUM_ORE_ID = id("deepslate_uranium_ore");
    public static final Identifier RAW_URANIUM_ID = id("raw_uranium");
    public static final Identifier URANIUM_INGOT_ID = id("uranium_ingot");
    public static final Identifier URANIUM_NUGGET_ID = id("uranium_nugget");
    public static final Identifier RAW_URANIUM_BLOCK_ID = id("raw_uranium_block");
    public static final Identifier URANIUM_BLOCK_ID = id("uranium_block");
    public static final Identifier SALT_ID = id("salt");
    public static final Identifier SALT_ALIAS = Ids.of("morefoods", "item_salt");

    private static final List<Item> ITEMS = new ArrayList<>();
    private static Block uraniumOre;
    private static Block deepslateUraniumOre;
    private static Block rawUraniumBlock;
    private static Block uraniumBlock;
    private static Item rawUranium;
    private static Item uraniumIngot;
    private static Item uraniumNugget;
    private static Item salt;

    private CoreMaterials() {
    }

    public static void registerBlocks(BiConsumer<Identifier, Block> registry) {
        FeatureState.freeze();
        if (!FeatureState.enabled(CoreFeatures.URANIUM) || uraniumOre != null) return;
        uraniumOre = new Block(ore(URANIUM_ORE_ID, MapColor.STONE, 3.0F, 3.0F, SoundType.STONE));
        deepslateUraniumOre = new Block(ore(DEEPSLATE_URANIUM_ORE_ID, MapColor.DEEPSLATE, 4.5F, 3.0F, SoundType.DEEPSLATE));
        rawUraniumBlock = new Block(storage(RAW_URANIUM_BLOCK_ID, MapColor.COLOR_GREEN, SoundType.STONE, NoteBlockInstrument.BASEDRUM));
        uraniumBlock = new Block(storage(URANIUM_BLOCK_ID, MapColor.COLOR_GREEN, SoundType.METAL, NoteBlockInstrument.IRON_XYLOPHONE));
        registry.accept(URANIUM_ORE_ID, uraniumOre);
        registry.accept(DEEPSLATE_URANIUM_ORE_ID, deepslateUraniumOre);
        registry.accept(RAW_URANIUM_BLOCK_ID, rawUraniumBlock);
        registry.accept(URANIUM_BLOCK_ID, uraniumBlock);
    }

    public static void registerItems(BiConsumer<Identifier, Item> registry) {
        FeatureState.freeze();
        if (FeatureState.enabled(CoreFeatures.URANIUM) && uraniumIngot == null) {
            if (uraniumOre == null) {
                throw new IllegalStateException("Workshop Core uranium blocks must be registered before items");
            }
            rawUranium = item(RAW_URANIUM_ID, registry);
            uraniumIngot = item(URANIUM_INGOT_ID, registry);
            uraniumNugget = item(URANIUM_NUGGET_ID, registry);
            blockItem(URANIUM_ORE_ID, uraniumOre, registry);
            blockItem(DEEPSLATE_URANIUM_ORE_ID, deepslateUraniumOre, registry);
            blockItem(RAW_URANIUM_BLOCK_ID, rawUraniumBlock, registry);
            blockItem(URANIUM_BLOCK_ID, uraniumBlock, registry);
        }
        if (FeatureState.enabled(CoreFeatures.SALT) && salt == null) {
            salt = item(SALT_ID, registry);
        }
    }

    /** {@code morefoods:item_salt} when the salt feature is on. */
    public static Map<Identifier, Identifier> aliases() {
        if (!FeatureState.enabled(CoreFeatures.SALT)) return Map.of();
        Map<Identifier, Identifier> out = new LinkedHashMap<>();
        out.put(SALT_ALIAS, SALT_ID);
        return out;
    }

    public static List<Item> tabItems() {
        return List.copyOf(ITEMS);
    }

    private static Item item(Identifier id, BiConsumer<Identifier, Item> registry) {
        Item created = new Item(CoreContent.properties(id));
        registry.accept(id, created);
        ITEMS.add(created);
        return created;
    }

    private static void blockItem(Identifier id, Block block, BiConsumer<Identifier, Item> registry) {
        Item.Properties props = CoreContent.properties(id);
        //? if >=26.1 {
        props = props.useBlockDescriptionPrefix();
        //?}
        Item created = new BlockItem(block, props);
        registry.accept(id, created);
        ITEMS.add(created);
    }

    private static BlockBehaviour.Properties ore(Identifier id, MapColor color, float hardness, float resistance, SoundType sound) {
        BlockBehaviour.Properties p = BlockBehaviour.Properties.of()
                .mapColor(color)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(hardness, resistance)
                .sound(sound);
        return withId(p, id);
    }

    private static BlockBehaviour.Properties storage(Identifier id, MapColor color, SoundType sound, NoteBlockInstrument instrument) {
        BlockBehaviour.Properties p = BlockBehaviour.Properties.of()
                .mapColor(color)
                .instrument(instrument)
                .requiresCorrectToolForDrops()
                .strength(5.0F, 6.0F)
                .sound(sound);
        return withId(p, id);
    }

    private static BlockBehaviour.Properties withId(BlockBehaviour.Properties p, Identifier id) {
        //? if >=26.1 {
        return p.setId(ResourceKey.create(Registries.BLOCK, id));
        //?} else {
        /*return p;
        *///?}
    }

    private static Identifier id(String path) {
        return Ids.of(WorkshopCore.MOD_ID, path);
    }
}
