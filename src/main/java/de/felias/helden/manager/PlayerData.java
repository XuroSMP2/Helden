package de.felias.helden.manager;

import java.util.UUID;

public final class PlayerData {
    public final UUID uuid;
    public String name = "?";
    public int hearts = -1;
    public boolean eliminated;
    public UUID link;
    public UUID target;
    public long targetSince;
    public String playtimeDate = "";
    public int playtimeSeconds;
    public long stealerCooldownUntil;
    /** Nach Combat-Log: beim nächsten Join am Spawn neu erscheinen. */
    public boolean pendingRespawn;
    /** Nach Revive/Reset im Offline-Zustand: Spectator wieder aufheben. */
    public boolean restoreMode;

    public PlayerData(UUID uuid) {
        this.uuid = uuid;
    }

    public void reset(int startHearts) {
        restoreMode = restoreMode || eliminated;
        hearts = startHearts;
        eliminated = false;
        link = null;
        target = null;
        targetSince = 0;
        playtimeDate = "";
        playtimeSeconds = 0;
        stealerCooldownUntil = 0;
        pendingRespawn = false;
    }
}
