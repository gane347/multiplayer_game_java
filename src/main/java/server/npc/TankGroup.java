package server.npc;

import java.util.ArrayList;
import java.util.List;
import shared.map.Base;
import server.memento.Memento;
import server.memento.UndoHistory;
import java.util.Set;


public final class TankGroup implements TankComponent {
    private final Base assignedBase;
    private final List<Base> bases;
    private String targetId;
    private NpcOrder order;
    private final UndoHistory history = new UndoHistory();
    private final Object identity = new Object();
    private long ownershipRevision;


    private static final class OrderMemento implements Memento {
        private final Object owner;
        private final long revision;
        private final NpcOrder.Mode mode;
        private final String team, issuer;
        private final int destination;
        private OrderMemento(Object owner, long revision, NpcOrder order, List<Base> bases) {
            this.owner = owner;
            this.revision = revision;
            mode = order == null ? null : order.mode();
            team = order == null ? null : order.team();
            issuer = order == null ? null : order.issuer();
            destination = order == null || order.destination() == null ? -1 : bases.indexOf(order.destination());
        }
    }
    private Memento save() { return new OrderMemento(identity, ownershipRevision, order, bases); }
    public boolean synchronizeOwnership() {
        long revision = assignedBase.getOwnershipRevision();
        if (revision == ownershipRevision) return false;
        ownershipRevision = revision;
        history.clear();
        setOrder(null);
        return true;
    }
    public void issueOrder(NpcOrder next) {
        synchronizeOwnership();
        history.record(save());
        setOrder(next);
    }
    public String restoreOrder(boolean redo, Set<String> friendlyPlayers) {
        synchronizeOwnership();
        Memento handle = history.peek(redo);
        if (!(handle instanceof OrderMemento saved) || saved.owner != identity || saved.revision != ownershipRevision)
            return "nothing to " + (redo ? "redo" : "undo");
        NpcOrder restored = saved.mode == null ? null : new NpcOrder(saved.mode, saved.team, saved.issuer,
                saved.destination < 0 ? null : bases.get(saved.destination));
        if (restored != null && (!java.util.Objects.equals(restored.team(), assignedBase.getTeam())
                || (restored.mode() == NpcOrder.Mode.PATROL && restored.destination() != null
                    && !restored.team().equals(restored.destination().getTeam()))
                || (restored.mode() == NpcOrder.Mode.CAPTURE && (restored.destination() != null
                    ? restored.team().equals(restored.destination().getTeam())
                    : bases.stream().allMatch(b -> restored.team().equals(b.getTeam()))))
                || (restored.mode() == NpcOrder.Mode.FOLLOW && !friendlyPlayers.contains(restored.issuer()))))
            return "saved order no longer valid";
        Memento previous = save();
        setOrder(restored);
        history.restored(redo, previous);
        return (redo ? "redone" : "undone") + " → " + (order == null ? "PATROL HOME" : order.mode());
    }
    public String historySummary() {
        synchronizeOwnership();
        return history.undoCount() + " undo, " + history.redoCount() + " redo";
    }
    public NpcOrder getOrder() { return order; }
    public void setOrder(NpcOrder order) { this.order = order; targetId = null; }
    public String getTargetId() { return targetId; }
    public void setTargetId(String id) { targetId = id; }
    private final List<TankComponent> children = new ArrayList<>();

    public TankGroup(Base assignedBase, List<Base> bases) {
        this.assignedBase = assignedBase;
        this.bases = List.copyOf(bases);
        this.ownershipRevision = assignedBase.getOwnershipRevision();
    }
    public Base getAssignedBase() { return assignedBase; }
    public void add(TankComponent component) { if (component != null) children.add(component); }
    public void remove(TankComponent component) { children.remove(component); }

    @Override
    public List<NpcTank> getTanks() {
        List<NpcTank> result = new ArrayList<>();
        for (TankComponent child : children) result.addAll(child.getTanks());
        return List.copyOf(result);
    }
}
