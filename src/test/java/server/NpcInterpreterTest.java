package server;

import server.npc.*;
import server.npc.interpreter.*;
import shared.map.Base;
import shared.map.maps.ClassicMap;
import shared.chat.ChatProtocol;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.lang.reflect.*;
import java.util.*;

public final class NpcInterpreterTest {
    private static void check(boolean value,String reason) {
        if(!value)throw new AssertionError(reason);
    }
    private static Object field(Object o,String name) throws Exception {
        Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);
    }
    private static void set(Object o,String name,Object value) throws Exception {
        Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,value);
    }
    @SuppressWarnings("unchecked")
    private static List<TankGroup> groups(Combat c) throws Exception {return (List<TankGroup>)field(c,"npcGroups");}
    @SuppressWarnings("unchecked")
    private static Map<String,Object> fighters(Combat c) throws Exception {return (Map<String,Object>)field(c,"fighters");}
    private static long time=System.currentTimeMillis();
    private static void tick(Combat c) throws Exception {
        Method m=Combat.class.getDeclaredMethod("updateNpcGroups",double.class,long.class);
        m.setAccessible(true);m.invoke(c,.1,time+=100);
    }
    private static void ticks(Combat c,int n) throws Exception {for(int i=0;i<n;i++)tick(c);}
    private static void position(Combat c,String id,String team,int x,int y) {
        c.onPosition(String.format("{\"type\":\"position\",\"id\":\"%s\",\"team\":\"%s\",\"tank\":\"medium\",\"x\":%d,\"y\":%d,\"ready\":true}",id,team,x,y));
    }
    private static Base base(ClassicMap map,int n) {
        return map.getObjects().stream().filter(Base.class::isInstance).map(Base.class::cast).toList().get(n-1);
    }
    private static Point2D location(Combat c,NpcTank n) throws Exception {
        var f=fighters(c).get(n.getId());
        return new Point2D.Double((int)field(f,"x"),(int)field(f,"y"));
    }
    private static double distanceTo(Combat c,NpcTank n,Base b)throws Exception {
        return location(c,n).distance(b.getX()+b.getWidth()/2.0,b.getY()+b.getHeight()/2.0);
    }
    private static void moveFighter(Combat c,NpcTank n,int x,int y)throws Exception {
        Object f=fighters(c).get(n.getId());
        set(f,"x",x);set(f,"y",y);set(f,"preciseX",(double)x);set(f,"preciseY",(double)y);
    }
    private static void expectError(Runnable action) {
        try{action.run();throw new AssertionError("Invalid rule/command accepted");}catch(IllegalArgumentException expected){}
    }

    private static void parserTest() {
        BehaviorInterpreter rules=RuleParser.parse("""
            IF BASE_UNDER_ATTACK OR ENEMY_VISIBLE AND NOT LOW_HEALTH(30) THEN DEFEND
            IF LOW_HEALTH(30) THEN RETREAT
            ELSE PATROL
            """);
        check(rules.interpret(new NpcContext(false,true,false,false,false,false,false,20))==BehaviorAction.RETREAT,"NOT and AND precedence");
        check(rules.interpret(new NpcContext(true,true,false,false,false,false,false,20))==BehaviorAction.DEFEND,"OR precedence");
        check(rules.interpret(new NpcContext(false,true,false,false,false,false,false,80))==BehaviorAction.DEFEND,"Healthy attack");
        check(rules.interpret(new NpcContext(false,false,false,false,false,false,false,80))==BehaviorAction.PATROL,"Else");
        var grouped=RuleParser.parse("IF (BASE_UNDER_ATTACK OR ENEMY_VISIBLE) AND NOT LOW_HEALTH(30) THEN DEFEND\nELSE PATROL");
        check(grouped.interpret(new NpcContext(true,true,false,false,false,false,false,20))==BehaviorAction.PATROL,"Parentheses");
        expectError(()->RuleParser.parse("IF MISSING THEN HUNT\nELSE PATROL"));
        expectError(()->RuleParser.parse("IF ENEMY_VISIBLE THEN SHOOT"));
        expectError(()->RuleParser.parse("IF ENEMY_VISIBLE & THEN HUNT\nELSE PATROL"));
        expectError(()->NpcCommandParser.parse("/npc all hunt 2"));
        expectError(()->NpcCommandParser.parse("/npc 0 patrol"));
        expectError(()->NpcCommandParser.parse("/npc all capture 999999999"));
        var ctx=new CommandContext(){
            public String issue(int group, NpcOrder.Mode mode,int dest){return group+":"+mode+":"+dest;}
            public String list(){return "list";}
        };
        check(NpcCommandParser.parse("/NPC B3 patrol B1").interpret(ctx).equals("3:PATROL:1"),"Command AST");
        check(NpcCommandParser.parse("/npc all capture").interpret(ctx).equals("0:CAPTURE:0"),"All/auto");
        check(NpcCommandParser.parse("/npc list").interpret(ctx).equals("list"),"List terminal");
        String text="Hello \"world\"! žąsis";
        check(ChatProtocol.decode(ChatProtocol.encode("chat",text),"chat",256).equals(text),"Unicode and quotes round-trip");
        expectError(()->ChatProtocol.decode("{\"type\":\"chat\",\"text\":\"YQ==\",\"id\":\"victim\"}","chat",256));
    }

    public static void main(String[] args)throws Exception {
        parserTest();
        ClassicMap map=new ClassicMap();
        List<String> events=new ArrayList<>();
        GameMediator mediator=new GameMediator(events::add,map);
        Combat c=(Combat)field(mediator,"combat");
        TankGroup g=groups(c).get(0);
        NpcTank n=g.getTanks().get(0);
        Base home=g.getAssignedBase(), redHome=base(map,1), enemyHome=base(map,2), destination=base(map,4);
        position(c,"red-player","red",300,650);position(c,"blue-player","blue",2150,900);
        check(c.interpretNpcCommand("red-player","/npc 3 hunt").contains("rejected"),"Neutral group unavailable");
        home.setTeam("red");tick(c);
        check(c.interpretNpcCommand("blue-player","/npc 3 hunt").contains("rejected"),"Opposing group unavailable");
        check(c.interpretNpcCommand("red-player","/npc 3 patrol 2").contains("rejected"),"Enemy patrol base rejected");
        check(c.interpretNpcCommand("red-player","/npc 3 capture 1").contains("rejected"),"Friendly capture rejected");
        check(c.interpretNpcCommand("red-player","/npc list").contains("B3 — red"),"Base listing");
        check(c.interpretNpcCommand("red-player","/npc 1 patrol").contains("rejected"),"Starting base has no group");
        // Remove unrelated groups from movement tests, leaving map walls and terrain intact.
        for(TankGroup other:groups(c))if(other!=g)for(NpcTank t:other.getTanks()){
            set(fighters(c).get(t.getId()),"ready",false);t.setRespawnAt(Long.MAX_VALUE);
        }
        check(c.interpretNpcCommand("red-player","/npc all hunt").startsWith("Order accepted"),"Hunt order");
        double initial=location(c,n).distance(2150,900);
        ticks(c,75);
        if(location(c,n).distance(2150,900)>=initial-30) {
            for(NpcTank t:g.getTanks()){
                Object f=fighters(c).get(t.getId());
                System.out.println(t.getId()+" pos="+location(c,t)+" path="+field(f,"path")+" goal="+field(f,"goal")+" hull="+field(f,"hullAngle")+" tank="+field(f,"tankType"));
            }
        }
        check("blue-player".equals(g.getTargetId()),"Hunt selects far-away enemy player");
        check(location(c,n).distance(2150,900)<initial-30,"Hunt moves toward enemy initial="+initial+" current="+location(c,n).distance(2150,900));
        c.removePlayer("blue-player");
        check(c.interpretNpcCommand("red-player","/npc 3 follow").startsWith("Order accepted"),"Follow order");
        double leaderDistance=location(c,n).distance(300,650);
        ticks(c,120);
        check(location(c,n).distance(300,650)<leaderDistance-100,"Escort moves toward issuing player");
        // Put a hostile tank near an escort and its commander.
        position(c,"red-player","red",600,600);
        moveFighter(c,n,650,600);
        position(c,"blue-player","blue",700,600);
        tick(c);
        check("blue-player".equals(g.getTargetId()),"Escort engages nearby enemy");
        c.removePlayer("blue-player");
        check(c.interpretNpcCommand("red-player","/npc 3 patrol 1").startsWith("Order accepted"),"Remote patrol order");
        ticks(c,360);
        check(distanceTo(c,n,redHome)<145,"Group reaches friendly remote base");
        check(c.interpretNpcCommand("red-player","/npc 3 patrol").startsWith("Order accepted"),"Home patrol order");
        ticks(c,360);
        check(distanceTo(c,n,home)<145,"Group returns to original base");
        check(c.interpretNpcCommand("red-player","/npc all capture 4").startsWith("Order accepted"),"Capture order");
        Rectangle area=new Rectangle(destination.getX(),destination.getY(),destination.getWidth(),destination.getHeight());
        boolean arrived=false;
        for(int i=0;i<650;i++){
            tick(c);
            if("red".equals(c.singleOccupyingTeam(area))){arrived=true;break;}
        }
        check(arrived,"Ordered NPC travels into a non-owned base");
        long start=10_000_000_000L;
        mediator.updateBaseCaptureAt(start);
        mediator.updateBaseCaptureAt(start+3_900_000_000L);
        check(destination.getTeam()==null,"Capture not complete before 4s");
        position(c,"blue-player","blue",destination.getX()+5,destination.getY()+5);
        mediator.updateBaseCaptureAt(start+4_000_000_000L);
        check(destination.getTeam()==null,"Contested captures reset");
        c.removePlayer("blue-player");
        mediator.updateBaseCaptureAt(start+4_100_000_000L);
        mediator.updateBaseCaptureAt(start+8_100_000_000L);
        check("red".equals(destination.getTeam()),"NPC completes normal capture");
        check(events.stream().anyMatch(s->s.contains("\"type\":\"baseState\"")&&s.contains("\"by\":\"npc-")),"NPC capture credited on wire");
        tick(c);
        check(g.getOrder().mode()==NpcOrder.Mode.PATROL && g.getOrder().destination()==destination,"Successful explicit mission patrols captured base");
        check(c.interpretNpcCommand("red-player","/npc 3 capture").startsWith("Order accepted"),"Automatic conquest order");
        check(g.getOrder().mode()==NpcOrder.Mode.CAPTURE&&g.getOrder().destination()==null,"Automatic conquest can choose another base");
        home.setTeam("blue");tick(c);
        check(g.getOrder()==null,"Orders erased on ownership change");
        check(c.interpretNpcCommand("red-player","/npc 3 hunt").contains("rejected"),"Former owner no longer controls group");
        check("blue".equals(field(fighters(c).get(n.getId()),"team")),"New owner controls group allegiance");
        System.out.println("NPC interpreter and mission regression checks passed.");
    }
}
