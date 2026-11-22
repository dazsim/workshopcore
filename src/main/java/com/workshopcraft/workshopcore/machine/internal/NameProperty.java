package com.workshopcraft.workshopcore.machine.internal;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.level.block.state.properties.Property;

/** Block state property whose values are plain names chosen by the mod that builds the block. */
public final class NameProperty extends Property<String> {
    private final List<String> values;
    private final Map<String, Integer> index = new HashMap<>();

    public NameProperty(String name, List<String> values) {
        super(name, String.class);
        if (values.isEmpty()) throw new IllegalArgumentException("Property " + name + " needs at least one value");
        this.values = List.copyOf(values);
        for (int i = 0; i < this.values.size(); i++) {
            final String v = this.values.get(i);
            if (!v.matches("[a-z0-9_]+")) throw new IllegalArgumentException("Bad value '" + v + "' for property " + name);
            if (index.put(v, i) != null) throw new IllegalArgumentException("Duplicate value '" + v + "' for property " + name);
        }
    }

    public boolean allows(String value) {
        return index.containsKey(value);
    }

    @Override
    public List<String> getPossibleValues() {
        return values;
    }

    @Override
    public String getName(String value) {
        return value;
    }

    @Override
    public Optional<String> getValue(String name) {
        return index.containsKey(name) ? Optional.of(name) : Optional.empty();
    }

    public int getInternalIndex(String value) {
        return index.getOrDefault(value, -1);
    }

    @Override
    public boolean equals(Object o) {
        return this == o || o instanceof NameProperty p && super.equals(o) && values.equals(p.values);
    }

    @Override
    public int generateHashCode() {
        return 31 * super.generateHashCode() + values.hashCode();
    }
}
