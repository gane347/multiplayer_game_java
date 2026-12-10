package server;

import server.memento.Memento;
import server.memento.RewindHistory;
import server.npc.NpcTank;
import shared.tank.Tank;
import shared.tank.state.StateManager;
import shared.tank.state.TankActions;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

final class Fighter implements TankActions {
    private final Combat combat;
    final String id;
    String team;
    String tankType;
    int x;
    int y;
    boolean ready;
    boolean teamLocked;
    int health;
    int maxHealth;
    int medkits;
    int rewindCharges;
    long rewindEpoch;
    private final RewindHistory rewindHistory = new RewindHistory();
    private final Object rewindIdentity = new Object();

    private static final class TankMemento implements Memento {
        private final Object owner;
        private final int x, y, health;
        private final double hull, turret;
        private TankMemento(Fighter f) {
            owner = f.rewindIdentity;
            x = f.x; y = f.y; health = f.health;
            hull = f.hullAngle; turret = f.turretAngle;
        }
    }

    void remember(long now) {
        if (canBeHit() && health > 0 && rewindHistory.due(now))
            rewindHistory.record(now, new TankMemento(this));
    }
    boolean rewind(long now, boolean automatic) {
        if (rewindCharges == 0 || !canBeHit() || health <= 0 || !states.getState().canMove()) return false;
        Memento handle = rewindHistory.at(now);
        if (!(handle instanceof TankMemento saved) || saved.owner != rewindIdentity) return false;
        if (automatic && saved.health <= health) return false;
        if (!combat.canRestorePosition(this, saved.x, saved.y)) return false;
        x = saved.x; y = saved.y;
        preciseX = x; preciseY = y;
        health = Math.min(maxHealth, saved.health);
        hullAngle = saved.hull; turretAngle = saved.turret;
        rewindCharges--;
        rewindEpoch++;
        rewindHistory.clear();
        combat.resetRoute(this);
        combat.emit(combat.rewindMessage(this));
        combat.emit(combat.inventoryMessage(this));
        return true;
    }
    long lastShotMillis;
    final StateManager states = new StateManager(this);
    boolean npc;
    double hullAngle;
    double turretAngle;
    long lastNpcBroadcastMillis;
    NpcTank controller;
    Tank npcTank;
    double preciseX, preciseY;
    Point2D.Double goal;
    List<Point2D.Double> path = new ArrayList<>();
    long nextPlan;

    Fighter(Combat combat, String id) {
        this.combat = combat;
        this.id = id;
    }

    void clearRewindHistory() { rewindHistory.clear(); }

    boolean canBeHit() {
        return states.getState().canBeHit() && ready && team != null;
    }

    @Override
    public void tankStateChanged(StateManager manager) {
        System.out.println("[server] " + id + " is now " + manager.getState().getName());
        combat.emit(combat.stateMessage(this));
    }

    @Override
    public void weaponStateChanged(StateManager manager) {
        combat.emit(combat.weaponMessage(this));
    }

    @Override
    public boolean isFullHealth() {
        return health >= maxHealth;
    }

    @Override
    public void heal(int percentOfMax) {
        health = Math.min(maxHealth, health + Math.max(1, maxHealth * percentOfMax / 100));
        combat.broadcastHealth(this);
    }

    @Override
    public void addRewindCharge() {
        rewindCharges++;
        combat.emit(combat.inventoryMessage(this));
    }

    @Override
    public void addMedkit() {
        medkits++;
        combat.emit(combat.inventoryMessage(this));
    }

    @Override
    public boolean takeMedkit() {
        if (medkits == 0) {
            return false;
        }
        medkits--;
        combat.emit(combat.inventoryMessage(this));
        return true;
    }

    @Override
    public boolean hasBaseToRespawnAt() {
        return combat.chooseRespawnBase(team) != null;
    }

    @Override
    public void respawnAtBase() {
        combat.respawn(this);
    }
}
