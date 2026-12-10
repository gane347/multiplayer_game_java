package server;

import server.npc.NpcNavigator;
import server.npc.TankGroup;
import server.npc.NpcTank;
import shared.map.maps.*;
import shared.map.AbstractMap;
import shared.artifact.Camouflage;
import shared.tank.Tank;
import shared.tank.NeutralTankAbstractFactory;
import client.flyweight.TankSkinFactory;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.lang.reflect.*;
import java.util.*;

/** Standalone regression test: run with assertions enabled, no JUnit dependency. */
public final class NpcRegressionTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    private static Object field(Object o,String name) throws Exception {
        Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);
    }
    private static Object call(Object o,String name,Class<?>[] types,Object... args) throws Exception {
        Method m=o.getClass().getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(o,args);
    }
    @SuppressWarnings("unchecked")
    private static Map<String,Object> fighters(Combat c) throws Exception {
        return (Map<String,Object>)field(c,"fighters");
    }
    @SuppressWarnings("unchecked")
    private static List<TankGroup> groups(Combat c) throws Exception {
        return (List<TankGroup>)field(c,"npcGroups");
    }
    private static long clock = System.currentTimeMillis();
    private static void update(Combat c) throws Exception {
        clock+=16;
        call(c,"updateNpcGroups",new Class<?>[]{double.class,long.class},0.016,clock);
    }
    private static void position(Combat c,String id,String team,int x,int y) {
        c.onPosition(String.format("{\"type\":\"position\",\"id\":\"%s\",\"team\":\"%s\",\"tank\":\"medium\",\"x\":%d,\"y\":%d,\"ready\":true}",id,team,x,y));
    }
    private static void mapTest(AbstractMap map) throws Exception {
        Combat c=new Combat(map,s->{});
        List<TankGroup> groups=groups(c);
        check(groups.size()==3,"Three non-home bases");
        check(map.getWidth()==2400 && map.getHeight()==1800,"Expanded world bounds");
        for(TankGroup g:groups){
            var b=g.getAssignedBase();
            double cx=b.getX()+b.getWidth()/2.0,cy=b.getY()+b.getHeight()/2.0;
            for(var object:map.getObjects()){
                if(object==b || !(object instanceof shared.map.Base || object instanceof shared.map.RespawnBeacon))continue;
                double distance=Point2D.distance(cx,cy,object.getX()+object.getWidth()/2.0,object.getY()+object.getHeight()/2.0);
                check(distance>110+265+30,"Other base/beacon outside maximum defender spawn and detection radius: "+distance);
            }
        }
        var factory=new shared.artifact.DefaultArtifactFactory(map);
        boolean outsideOldBounds=false;
        for(int i=0;i<100;i++){
            var a=factory.createArtifact("ammobox");
            check(a.getX()+a.getWidth()<=map.getWidth() && a.getY()+a.getHeight()<=map.getHeight(),"Artifact inside world");
            outsideOldBounds|=a.getX()>800 || a.getY()>600;
        }
        check(outsideOldBounds,"Artifacts use enlarged map");
        check(fighters(c).size()==6,"Six NPCs");
        for(TankGroup g:groups){
            check(g.getTanks().size()==2,"Two tanks per group");
            for(NpcTank n:g.getTanks()){
                Object f=fighters(c).get(n.getId());
                check("neutral".equals(field(f,"team")),"Initially neutral");
                check((boolean)field(f,"ready"),"Valid spawn");
            }
        }
        Map<String,Point2D.Double> starts=new HashMap<>();
        for(var e:fighters(c).entrySet())starts.put(e.getKey(),new Point2D.Double((double)field(e.getValue(),"preciseX"),(double)field(e.getValue(),"preciseY")));
        Map<String,Double> traveled=new HashMap<>();
        for(int i=0;i<500;i++){
            update(c);
            for(var e:fighters(c).entrySet()){
                Point2D.Double last=starts.get(e.getKey());
                Point2D.Double current=new Point2D.Double((double)field(e.getValue(),"preciseX"),(double)field(e.getValue(),"preciseY"));
                traveled.merge(e.getKey(),last.distance(current),Double::sum);
                starts.put(e.getKey(),current);
            }
        }
        for(var e:fighters(c).entrySet()){
            Object f=e.getValue();
            check(traveled.get(e.getKey())>20,"NPC moved in patrol "+e.getKey()+" distance="+traveled.get(e.getKey()));
            Rectangle a=new Rectangle((int)field(f,"x"),(int)field(f,"y"),((Tank)field(f,"npcTank")).getSize(),((Tank)field(f,"npcTank")).getSize());
            for(Object object:map.getObjects())if(object instanceof shared.map.Wall w)
                check(!a.intersects(new Rectangle(w.getX(),w.getY(),w.getWidth(),w.getHeight())),"No wall overlap");
            for(var other:fighters(c).entrySet())if(!other.getKey().equals(e.getKey())){
                Object b=other.getValue();int size=((Tank)field(b,"npcTank")).getSize();
                check(!a.intersects(new Rectangle((int)field(b,"x"),(int)field(b,"y"),size,size)),"No tank overlap");
            }
        }
        TankGroup g=groups.get(0);
        g.getAssignedBase().setTeam("blue");update(c);
        for(NpcTank n:g.getTanks())check("blue".equals(field(fighters(c).get(n.getId()),"team")),"Capture changes allegiance");
    }
    public static void main(String[] args) throws Exception {
        NpcNavigator nav=new NpcNavigator(800,600,15,List.of(new Rectangle(200,100,20,150)));
        Point2D.Double start=new Point2D.Double(150,160),end=new Point2D.Double(270,160);
        var route=nav.path(start,end);
        check(route.size()>1 && route.get(route.size()-1).equals(end),"Routes around wall");
        Point2D.Double previous=start;
        for(var p:route){check(nav.clear(previous,p),"Every segment clear");previous=p;}
        mapTest(new ClassicMap());mapTest(new IcefieldMap());mapTest(new RuinsMap());
        List<String> messages=new ArrayList<>();
        Combat c=new Combat(new ClassicMap(),messages::add);
        TankGroup group=groups(c).get(0);
        position(c,"blue-scout","blue",1080,410);update(c);
        check("blue-scout".equals(group.getTargetId()),"Normal detection alerts entire group");
        for(NpcTank n:group.getTanks())check("blue-scout".equals(n.getTargetId()),"Shared target");
        position(c,"red-player","red",1205,335);update(c);
        check("red-player".equals(group.getTargetId()),"Capture takes priority over scout");
        c.removePlayer("blue-scout");
        c.onArtifactPicked("red-player",new Camouflage("cam",1205,335));update(c);
        check(group.getTargetId()==null,"Camouflage cancels group target");
        c.onFire("{\"id\":\"red-player\",\"angle\":0}");update(c);
        check("red-player".equals(group.getTargetId()),"Firing reveals player again");
        position(c,"red-player","red",1610,390);update(c);
        check(group.getTargetId()==null,"Bush cancels target");
        Object concealed=fighters(c).get("red-player");
        check(!(boolean)call(c,"visibleEnemy",new Class<?>[]{concealed.getClass(),String.class},concealed,"neutral"),"Bush blocks visibility independently of distance");
        position(c,"blue-player","blue",1205,335);update(c);
        check("blue-player".equals(group.getTargetId()),"Neutral targets blue capturer");
        group.getAssignedBase().setTeam("blue");update(c);
        check(group.getTargetId()==null,"Captured defenders ignore friendly blue and hidden red");
        NpcTank npc=group.getTanks().get(0);Object f=fighters(c).get(npc.getId());
        call(c,"die",new Class<?>[]{f.getClass(),String.class},f,"red-player");
        check(!((boolean)field(f,"ready")) && npc.getRespawnAt()>System.currentTimeMillis()+29000,"30 second respawn timer");
        npc.setRespawnAt(System.currentTimeMillis()-1);update(c);
        Object spawned=fighters(c).get(npc.getId());
        check(spawned!=f && (boolean)field(spawned,"ready") && "blue".equals(field(spawned,"team")),"Respawn with current owner");
        check(messages.stream().anyMatch(s->s.contains("\"type\":\"respawn\"")&&s.contains(npc.getId())),"Respawn wire event");
        check(new NeutralTankAbstractFactory().createTank("medium").getFactoryTeam().equals("neutral"),"Neutral abstract factory");
        check(new TankSkinFactory().getSkin("neutral").getTeam().equals("neutral"),"Neutral skin");
        System.out.println("NPC regression checks passed.");
    }
}
