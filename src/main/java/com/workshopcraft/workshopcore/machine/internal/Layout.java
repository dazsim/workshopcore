package com.workshopcraft.workshopcore.machine.internal;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;

/** Save layout helpers. Layout 1 is Simple Machines' layout plus Core's extra keys. Not API. */
public final class Layout {
    public static final String KEY = "wc_layout";
    public static final int CURRENT = 1;

    private Layout() {
    }

    /** Parses a stored id. A bare id (no colon) belongs to the given namespace. */
    public static Identifier id(String s, String bareNamespace) {
        if (s == null || s.isEmpty()) return null;
        final Identifier id = s.indexOf(':') < 0 ? Identifier.tryParse(bareNamespace + ":" + s) : Identifier.tryParse(s);
        return CoreContent.resolve(id);
    }

    public static List<Identifier> ids(String s, String bareNamespace) {
        final List<Identifier> out = new ArrayList<>();
        if (s == null || s.isEmpty()) return out;
        for (String part : s.split(",")) {
            final Identifier id = id(part.trim(), bareNamespace);
            if (id != null) out.add(id);
        }
        return out;
    }

    public static String join(List<Identifier> ids) {
        final StringBuilder b = new StringBuilder();
        for (Identifier id : ids) {
            if (b.length() > 0) b.append(',');
            b.append(id);
        }
        return b.toString();
    }

    public static String str(Identifier id) {
        return id == null ? "" : id.toString();
    }
}
