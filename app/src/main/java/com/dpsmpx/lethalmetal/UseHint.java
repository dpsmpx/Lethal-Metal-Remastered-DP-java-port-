package com.dpsmpx.lethalmetal;

/** Immutable, worker-published contextual USE label; no UI reads of live engine objects. */
public enum UseHint {
    NONE("USE / LIFT"), CALL("CALL LIFT"), RIDE("RIDE LIFT"), MOVING("LIFT MOVING"),
    HEALTH("TAKE HEALTH"), AMMO("TAKE AMMO"), HEALTH_FULL("HEALTH FULL"), AMMO_FULL("AMMO FULL");
    public final String label;
    UseHint(String label){this.label=label;}
}
