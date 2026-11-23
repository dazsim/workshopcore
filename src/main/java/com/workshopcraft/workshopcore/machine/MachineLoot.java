package com.workshopcraft.workshopcore.machine;

import java.util.ArrayList;
import java.util.List;

/**
 * Loot table generator for machine blocks. The machine drops as one item keeping its parts and energy; contents spill
 * from the block entity. Default is Simple Machines' rule: only mined with a pickaxe, otherwise nothing drops.
 * Pure Java, so it also runs from the jar:
 * {@code java -cp workshopcore.jar com.workshopcraft.workshopcore.machine.MachineLoot yourmod:grinder --props tier,panel [--height2] [--keep-parts] [--legacy] [--components a,b] [--root Key]}
 */
public final class MachineLoot {
    public static final List<String> CORE_COMPONENTS = List.of("workshopcore:energy", "workshopcore:worktop", "workshopcore:upgrades", "workshopcore:drive", "workshopcore:board");

    private final String block;
    private final List<String> properties = new ArrayList<>();
    private List<String> components = CORE_COMPONENTS;
    private String rootKey = "WorkshopCore";
    private boolean height2;
    private boolean keepParts;

    private MachineLoot(String block) {
        this.block = block;
    }

    public static MachineLoot builder(String blockId) {
        return new MachineLoot(blockId);
    }

    /** Block state properties to keep on the item, e.g. "tier", "panel". See {@link MachineBlock#lootProperties()}. */
    public MachineLoot properties(String... names) {
        properties.addAll(List.of(names));
        return this;
    }

    public MachineLoot properties(List<String> names) {
        properties.addAll(names);
        return this;
    }

    /** Component ids copied from the block entity (26.x, 1.21.1). Default {@link #CORE_COMPONENTS}. */
    public MachineLoot components(String... ids) {
        components = List.of(ids);
        return this;
    }

    /** 1.20.1 root NBT key (MachineComponents.storageKey()). Default "WorkshopCore". */
    public MachineLoot rootKey(String key) {
        rootKey = key;
        return this;
    }

    /** Only the lower half drops. */
    public MachineLoot height2() {
        height2 = true;
        return this;
    }

    /** D5 flipped: drop the machine whatever the tool. The block must not require the correct tool either. */
    public MachineLoot keepPartsWithoutTool() {
        keepParts = true;
        return this;
    }

    /** The loot table; legacy is the 1.20.1 form (copy_nbt, tag predicate). */
    public String json(boolean legacy) {
        final StringBuilder f = new StringBuilder();
        if (legacy) {
            f.append("{\"function\":\"minecraft:copy_nbt\",\"source\":\"block_entity\",\"ops\":[{\"source\":\"").append(rootKey)
                    .append("\",\"target\":\"").append(rootKey).append("\",\"op\":\"replace\"}]}");
        } else {
            f.append("{\"function\":\"minecraft:copy_components\",\"source\":\"block_entity\",\"include\":").append(list(components)).append('}');
        }
        if (!properties.isEmpty()) {
            f.append(",{\"function\":\"minecraft:copy_state\",\"block\":\"").append(block).append("\",\"properties\":").append(list(properties)).append('}');
        }
        final List<String> conditions = new ArrayList<>();
        if (!keepParts) {
            conditions.add(legacy
                    ? "{\"condition\":\"minecraft:match_tool\",\"predicate\":{\"tag\":\"minecraft:pickaxes\"}}"
                    : "{\"condition\":\"minecraft:match_tool\",\"predicate\":{\"items\":\"#minecraft:pickaxes\"}}");
        }
        if (height2) {
            conditions.add("{\"condition\":\"minecraft:block_state_property\",\"block\":\"" + block + "\",\"properties\":{\"half\":\"lower\"}}");
        }
        final StringBuilder s = new StringBuilder();
        s.append("{\"type\":\"minecraft:block\",\"pools\":[{\"rolls\":1,");
        if (!conditions.isEmpty()) s.append("\"conditions\":[").append(String.join(",", conditions)).append("],");
        s.append("\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"").append(block).append("\",\"functions\":[").append(f).append("]}]}]}");
        return s.toString();
    }

    private static String list(List<String> values) {
        final StringBuilder s = new StringBuilder("[");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) s.append(',');
            s.append('"').append(values.get(i)).append('"');
        }
        return s.append(']').toString();
    }

    public static void main(String[] args) {
        if (args.length == 0) {
            System.err.println("usage: MachineLoot <block id> [--props a,b] [--height2] [--keep-parts] [--legacy] [--components a,b] [--root Key]");
            System.exit(2);
        }
        final MachineLoot loot = builder(args[0]);
        boolean legacy = false;
        for (int i = 1; i < args.length; i++) {
            switch (args[i]) {
                case "--props" -> loot.properties(args[++i].split(","));
                case "--height2" -> loot.height2();
                case "--keep-parts" -> loot.keepPartsWithoutTool();
                case "--legacy" -> legacy = true;
                case "--components" -> loot.components(args[++i].split(","));
                case "--root" -> loot.rootKey(args[++i]);
                default -> throw new IllegalArgumentException("unknown option " + args[i]);
            }
        }
        System.out.println(loot.json(legacy));
    }
}
