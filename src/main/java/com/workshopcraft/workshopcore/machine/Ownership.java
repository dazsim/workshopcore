package com.workshopcraft.workshopcore.machine;

import com.workshopcraft.workshopcore.compat.ValueInput;
import com.workshopcraft.workshopcore.compat.ValueOutput;
import java.util.UUID;
import net.minecraft.world.entity.player.Player;

/** Owner and private flag, saved as "owner" and "private" (only when set). Private machines open for their owner only. */
public final class Ownership {
    private UUID owner;
    private boolean priv;
    private final Runnable onChange;

    public Ownership(Runnable onChange) {
        this.onChange = onChange == null ? () -> { } : onChange;
    }

    public UUID owner() {
        return owner;
    }

    public void setOwner(UUID owner) {
        this.owner = owner;
        onChange.run();
    }

    public boolean isPrivate() {
        return priv;
    }

    public void setPrivate(boolean priv) {
        this.priv = priv;
        onChange.run();
    }

    public boolean isOwner(Player player) {
        return player != null && owner != null && owner.equals(player.getUUID());
    }

    /** Flips private. Callable from a menu packet; checks the owner. Returns false if player is not the owner. */
    public boolean toggle(Player player) {
        if (!isOwner(player)) return false;
        setPrivate(!priv);
        return true;
    }

    /** True unless private and player is someone else. */
    public boolean canOpen(Player player) {
        return !priv || owner == null || isOwner(player);
    }

    public void load(ValueInput in, String ownerKey, String privateKey) {
        final String s = in.getStringOr(ownerKey, "");
        UUID u = null;
        if (!s.isEmpty()) {
            try {
                u = UUID.fromString(s);
            } catch (IllegalArgumentException ignored) {
            }
        }
        owner = u;
        priv = in.getBooleanOr(privateKey, false);
    }

    public void load(ValueInput in) {
        load(in, "owner", "private");
    }

    public void save(ValueOutput out, String ownerKey, String privateKey) {
        if (owner != null) out.putString(ownerKey, owner.toString());
        if (priv) out.putBoolean(privateKey, true);
    }

    public void save(ValueOutput out) {
        save(out, "owner", "private");
    }
}
