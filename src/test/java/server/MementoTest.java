package server;

import server.memento.Memento;
import server.memento.RewindHistory;
import server.npc.TankGroup;
import server.npc.NpcOrder;
import shared.artifact.Artifact;
import shared.artifact.DefaultArtifactFactory;
import shared.artifact.Rewind;
import shared.map.Base;
import shared.map.maps.ClassicMap;
import java.lang.reflect.*;
import java.util.*;

public final class MementoTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    private static Object field(Object o, String name) throws Exception {
        Field f=o.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(o);
    }
    @SuppressWarnings("unchecked")
    private static Map<String,Fighter> fighters(Combat c) throws Exception {
        return (Map<String,Fighter>)field(c,"fighters");
    }
    private static boolean position(Combat c,String id,String team,int x,int y,int epoch) {
        return c.onPosition(String.format(Locale.ROOT,
            "{\"type\":\"position\",\"id\":\"%s\",\"team\":\"%s\",\"tank\":\"medium\",\"x\":%d,\"y\":%d,\"ready\":true,\"hull\":1.25,\"turret\":2.5,\"epoch\":%d}",
            id,team,x,y,epoch));
    }
    private static void opaque(Class<?> cls, String nested) {
        Class<?> snapshot=Arrays.stream(cls.getDeclaredClasses()).filter(c->c.getSimpleName().equals(nested)).findFirst().orElseThrow();
        check(Modifier.isPrivate(snapshot.getModifiers()) && Modifier.isFinal(snapshot.getModifiers()),"Snapshot must be private and final");
        check(Memento.class.isAssignableFrom(snapshot),"Opaque interface");
        for (Field f:snapshot.getDeclaredFields()) {
            check(Modifier.isPrivate(f.getModifiers()) && Modifier.isFinal(f.getModifiers()),"Private immutable fields");
            check(!Base.class.isAssignableFrom(f.getType()),"No live Base object stored in snapshot");
        }
        check(snapshot.getDeclaredMethods().length==0,"No snapshot getters, setters or generated toString");
        check(Memento.class.getDeclaredMethods().length==0,"Narrow interface exposes no state");
    }
    public static void main(String[] args) throws Exception {
        ClassicMap map = new ClassicMap();
        List<String> events = new ArrayList<>();
        Map<String,Artifact> artifacts = new HashMap<>();
        Combat c = new Combat(map,events::add,artifacts);
        position(c,"red", "red",300,650,0);
        position(c,"blue","blue",2100,900,0);
        Fighter f = fighters(c).get("red");
        int hp = f.health;
        long now = System.nanoTime();
        f.remember(now-RewindHistory.DELAY_NANOS-50_000_000L);
        position(c,"red","red",510,650,0);
        f.health=hp/2;
        f.hullAngle=0; f.turretAngle=0;
        check(!c.onUseRewind("{\"id\":\"red\"}"),"No charge: reject");
        Artifact a = new DefaultArtifactFactory(map).createArtifactAt("rewind","r1",510,650);
        check(a instanceof Rewind,"Factory recognizes rewind");
        artifacts.put(a.getId(), a);
        check(!c.pickUpArtifact("blue","r1"),"Far-away player cannot pick up rewind");
        check(c.pickUpArtifact("red","r1") && f.rewindCharges==1,"Actual pickup grants charge");
        check(!c.pickUpArtifact("red","r1"),"Cannot collect twice");
        position(c,"blue","blue",300,650,0);
        check(!c.onUseRewind("{\"id\":\"red\"}") && f.rewindCharges==1,"Blocked destination retains charge");
        position(c,"blue","blue",2100,900,0);
        check(c.onUseRewind("{\"id\":\"red\",\"hp\":99999,\"px\":1}"),"Valid rewind, extra fields ignored");
        check(f.x==300 && f.y==650 && f.health==hp && f.hullAngle==1.25 && f.turretAngle==2.5,"Exact saved state restored");
        check(f.rewindCharges==0 && f.rewindEpoch==1,"Charge consumed and epoch advanced");
        check(events.stream().anyMatch(s->s.contains("\"type\":\"rewind\"")&&s.contains("\"target\":\"red\"")),"Rewind broadcast");
        check(!position(c,"red","red",510,650,0) && f.x==300,"Stale movement refused");
        check(position(c,"red","red",310,650,1),"Current epoch movement accepted");
        f.addRewindCharge();
        check(!f.rewind(System.nanoTime(),false),"Cannot reuse discarded timeline");
        f.remember(now-RewindHistory.DELAY_NANOS-50_000_000L);
        c.onPosition("{\"id\":\"red\",\"team\":\"red\",\"tank\":\"heavy\",\"x\":310,\"y\":650,\"ready\":true,\"epoch\":1}");
        check(!f.rewind(System.nanoTime(),false),"Tank change clears timeline");
        f.clearRewindHistory(); f.x=0; f.y=0;
        f.remember(now-RewindHistory.DELAY_NANOS-50_000_000L); f.x=310; f.y=650;
        check(!f.rewind(System.nanoTime(),false),"Wall collision refuses rewind");
        f.clearRewindHistory();
        f.remember(now-RewindHistory.DELAY_NANOS-50_000_000L);
        f.health=f.maxHealth/3;
        check(f.rewind(System.nanoTime(),true),"Automatic rewind when health improves");

        List<Base> bases=map.getObjects().stream().filter(Base.class::isInstance).map(Base.class::cast).toList();
        Base b3=bases.get(2), b4=bases.get(3);
        b3.setTeam("red"); b4.setTeam("red");
        check(c.interpretNpcCommand("blue","/npc 3 undo").contains("rejected"),"Enemy cannot restore");
        check(c.interpretNpcCommand("red","/npc all hunt").startsWith("Order accepted"),"Friendly groups ordered");
        check(c.interpretNpcCommand("red","/npc all follow").startsWith("Order accepted"),"Follow");
        check(c.interpretNpcCommand("red","/npc all undo").contains("B3: undone → HUNT"),"Undo all");
        check(c.interpretNpcCommand("red","/npc 3 redo").contains("redone → FOLLOW"),"Redo one");
        check(c.interpretNpcCommand("red","/npc 3 undo").contains("undone → HUNT"),"Undo again");
        check(c.interpretNpcCommand("red","/npc 3 patrol 1").startsWith("Order accepted"),"New order");
        check(c.interpretNpcCommand("red","/npc 3 redo").contains("nothing to redo"),"New order clears redo");
        check(c.interpretNpcCommand("red","/npc 3 hunt").startsWith("Order accepted"),"New hunt order");
        bases.get(0).setTeam("blue");
        check(c.interpretNpcCommand("red","/npc 3 undo").contains("no longer valid"),"No restoring invalid patrol territory");
        bases.get(0).setTeam("red");
        check(c.interpretNpcCommand("red","/npc 3 undo").contains("undone → PATROL"),"Valid order can restore again");
        b3.setTeam("blue"); b3.setTeam("red"); // two changes even between simulated ticks
        check(c.interpretNpcCommand("red","/npc 3 history").contains("0 undo, 0 redo"),"Ownership revisions erase history");
        check(c.interpretNpcCommand("red","/npc 3 undo").contains("nothing to undo"),"No cross-ownership restore");
        check(c.interpretNpcCommand("red","/npc 3 undo 1").contains("rejected"),"Invalid grammar refused");
        opaque(Fighter.class,"TankMemento"); opaque(TankGroup.class,"OrderMemento");
        System.out.println("Memento rewind, command history, authorization and encapsulation checks passed.");
    }
}
