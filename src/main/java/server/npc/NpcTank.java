package server.npc;

import shared.map.Base;
import java.util.List;

public final class NpcTank implements TankComponent {
    private final String id;
    private final Base assignedBase;
    private double patrolAngle;
    private String targetId;
    private long respawnAt;

    public NpcTank(String id, Base assignedBase, double patrolAngle) {
        this.id = id;
        this.assignedBase = assignedBase;
        this.patrolAngle = patrolAngle;
    }

    public String getId() { return id; }
    public Base getAssignedBase() { return assignedBase; }
    public double getPatrolAngle() { return patrolAngle; }
    public void setPatrolAngle(double angle) { patrolAngle = angle; }
    public String getTargetId() { return targetId; }
    public void setTargetId(String id) { targetId = id; }
    public long getRespawnAt() { return respawnAt; }
    public void setRespawnAt(long value) { respawnAt = value; }

    @Override
    public List<NpcTank> getTanks() { return List.of(this); }
}
