package com.workshopcraft.workshopcore.machine;

import java.util.ArrayList;
import java.util.List;

/**
 * Loot table generator for machine blocks. The machine drops as one item keeping its parts and energy; contents spill
 * from the block entity. By default it drops whatever the tool; {@link #tool} adds a match_tool condition (Simple
 * Machines uses "pickaxe"). Pure Java, so it also runs from the jar:
 * {@code java -cp workshopcore.jar com.workshopcraft.workshopcore.machine.MachineLoot yourmod:grinder --props tier,panel [--height2] [--tool pickaxe] [--format 1.20.1|1.21|26.3] [--components a,b] [--root Key]}
 */
public final class MachineLoot {
    public static final List<String> CORE_COMPONENTS = List.of("workshopcore:energy", "workshopcore:worktop", "workshopcore:upgrades", "workshopcore:drive", "workshopcore:board");

    private final String block;
    private final List<String> properties = new ArrayList<>();
    private List<String> components = CORE_COMPONENTS;
    private String rootKey = "WorkshopCore";
    private boolean height2;
    private String tool;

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

    /** Same as tool(null): drop the machine whatever the tool. This is the default. */
    public MachineLoot keepPartsWithoutTool() {
        tool = null;
        return this;
    }

    /**
     * Only drop when mined with this tool: an item tag such as "#minecraft:pickaxes", or "pickaxe", "axe", "shovel",
     * "hoe" for the matching vanilla tag. Null (the default) drops whatever the tool. Simple Machines passes "pickaxe".
     */
    public MachineLoot tool(String tool) {
        if (tool == null || tool.isEmpty() || tool.equals("none")) this.tool = null;
        else if (tool.startsWith("#")) this.tool = tool.substring(1);
        else if (tool.contains(":")) this.tool = tool;
        else this.tool = "minecraft:" + tool + "s";
        return this;
    }

    /** Loot table formats. */
    public enum Format {
        /** 1.20.1: copy_nbt, tag predicates. */
        LEGACY,
        /** 1.21.1 to 26.2: copy_components, "conditions" and "functions" lists. */
        MODERN,
        /** 26.3: one "condition" and "modifier" per node, keyed by "type". */
        V26_3
    }

    /** The loot table; legacy is the 1.20.1 form (copy_nbt, tag predicate). */
    public String json(boolean legacy) {
        return json(legacy ? Format.LEGACY : Format.MODERN);
    }

    public String json(Format format) {
        final boolean v263 = format == Format.V26_3;
        final String fk = v263 ? "type" : "function";
        final String ck = v263 ? "type" : "condition";
        final List<String> f = new ArrayList<>();
        if (format == Format.LEGACY) {
            f.add("{\"function\":\"minecraft:copy_nbt\",\"source\":\"block_entity\",\"ops\":[{\"source\":\"" + rootKey
                    + "\",\"target\":\"" + rootKey + "\",\"op\":\"replace\"}]}");
        } else {
            f.add("{\"" + fk + "\":\"minecraft:copy_components\",\"source\":\"block_entity\",\"include\":" + list(components) + "}");
        }
        if (!properties.isEmpty()) {
            f.add("{\"" + fk + "\":\"minecraft:copy_state\",\"block\":\"" + block + "\",\"properties\":" + list(properties) + "}");
        }
        final List<String> conditions = new ArrayList<>();
        if (tool != null) {
            conditions.add(format == Format.LEGACY
                    ? "{\"condition\":\"minecraft:match_tool\",\"predicate\":{\"tag\":\"" + tool + "\"}}"
                    : "{\"" + ck + "\":\"minecraft:match_tool\",\"predicate\":{\"items\":\"#" + tool + "\"}}");
        }
        if (height2) {
            conditions.add(v263
                    ? "{\"type\":\"minecraft:match_block\",\"blocks\":\"" + block + "\",\"state\":{\"half\":\"lower\"}}"
                    : "{\"condition\":\"minecraft:block_state_property\",\"block\":\"" + block + "\",\"properties\":{\"half\":\"lower\"}}");
        }
        final StringBuilder s = new StringBuilder();
        s.append("{\"type\":\"minecraft:block\",\"pools\":[{\"rolls\":1,");
        if (!conditions.isEmpty()) {
            if (!v263) s.append("\"conditions\":[").append(String.join(",", conditions)).append("],");
            else if (conditions.size() == 1) s.append("\"condition\":").append(conditions.get(0)).append(',');
            else s.append("\"condition\":{\"type\":\"minecraft:all_of\",\"terms\":[").append(String.join(",", conditions)).append("]},");
        }
        s.append("\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"").append(block).append("\",");
        if (!v263) s.append("\"functions\":[").append(String.join(",", f)).append(']');
        else if (f.size() == 1) s.append("\"modifier\":").append(f.get(0));
        else s.append("\"modifier\":[").append(String.join(",", f)).append(']');
        s.append("}]}]}");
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
            System.err.println("usage: MachineLoot <block id> [--props a,b] [--height2] [--tool pickaxe|#tag] [--format 1.20.1|1.21|26.3] [--legacy] [--components a,b] [--root Key]");
            System.exit(2);
        }
        final MachineLoot loot = builder(args[0]);
        Format format = Format.MODERN;
        for (int i = 1; i < args.length; i++) {
            switch (args[i]) {
                case "--props" -> loot.properties(args[++i].split(","));
                case "--height2" -> loot.height2();
                case "--keep-parts" -> loot.keepPartsWithoutTool();
                case "--legacy" -> format = Format.LEGACY;
                case "--tool" -> loot.tool(args[++i]);
                case "--format" -> format = switch (args[++i]) {
                    case "1.20.1", "legacy" -> Format.LEGACY;
                    case "26.3" -> Format.V26_3;
                    default -> Format.MODERN;
                };
                case "--components" -> loot.components(args[++i].split(","));
                case "--root" -> loot.rootKey(args[++i]);
                default -> throw new IllegalArgumentException("unknown option " + args[i]);
            }
        }
        System.out.println(loot.json(format));
    }
}
