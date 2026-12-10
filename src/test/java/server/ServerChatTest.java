package server;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;
import shared.chat.ChatProtocol;
import shared.map.AbstractMap;
import shared.map.Base;
import java.net.URI;
import java.util.concurrent.*;
import java.util.function.Predicate;
import java.lang.reflect.Field;

public final class ServerChatTest {
    private static void check(boolean value,String reason) {
        if(!value)throw new AssertionError(reason);
    }
    private static class TestClient extends WebSocketClient {
        final BlockingQueue<String> messages=new LinkedBlockingQueue<>();
        TestClient(int port)throws Exception {super(new URI("ws://127.0.0.1:"+port));}
        public void onOpen(ServerHandshake handshake){}
        public void onMessage(String message){
            if(message.startsWith("{\"type\":\"chatMessage\""))messages.add(ChatProtocol.decode(message,"chatMessage",4096));
            else if(message.startsWith("{\"type\":\"rewind\""))messages.add(message);
            else if(message.contains("\"type\":\"connectionSuccess\""))messages.add("CONNECTED");
        }
        public void onClose(int code,String reason,boolean remote){}
        public void onError(Exception ex){System.err.println(ex);}
        boolean await(Predicate<String> predicate,long millis)throws Exception {
            long until=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(millis);
            while(System.nanoTime()<until){
                String m=messages.poll(Math.max(1,until-System.nanoTime()),TimeUnit.NANOSECONDS);
                if(m!=null&&predicate.test(m))return true;
            }
            return false;
        }
        void join(String id)throws Exception{
            check(connectBlocking(3,TimeUnit.SECONDS),"Connect");
            send("{\"type\":\"join\",\"id\":\""+id+"\"}");
            check(await("CONNECTED"::equals,3000),"Join accepted");
        }
        void position(String id,String team,int x,int y) {
            send(String.format("{\"type\":\"position\",\"id\":\"%s\",\"team\":\"%s\",\"tank\":\"heavy\",\"x\":%d,\"y\":%d,\"ready\":true}",id,team,x,y));
        }
        void chat(String text)throws Exception{Thread.sleep(230);send(ChatProtocol.encode("chat",text));}
    }
    static Object field(Object o,String name)throws Exception{
        Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);
    }
    public static void main(String[] args)throws Exception {
        Server server=new Server(0);
        TestClient red=null, blue=null;
        server.start();
        try{
            long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
            while(server.getPort()==0 && System.nanoTime()<deadline)Thread.sleep(20);
            check(server.getPort()>0,"Server started");
            red=new TestClient(server.getPort());blue=new TestClient(server.getPort());
            red.join("red-test");blue.join("blue-test");
            red.position("red-test","red",300,600);blue.position("blue-test","blue",2100,900);
            Thread.sleep(250);
            GameMediator mediator=(GameMediator)field(server,"gameMediator");
            AbstractMap map=(AbstractMap)field(mediator,"gameMap");
            Base controlled=map.getObjects().stream().filter(Base.class::isInstance).map(Base.class::cast).skip(2).findFirst().orElseThrow();
            controlled.setTeam("red");
            red.chat("Hello \"tanks\"!");
            check(red.await(s->s.equals("red-test: Hello \"tanks\"!"),3000),"Sender receives chat");
            check(blue.await(s->s.equals("red-test: Hello \"tanks\"!"),3000),"Other client receives chat");
            red.chat("/npc 3 hunt");
            check(red.await(s->s.contains("Order accepted: HUNT"),3000),"Friendly command accepted");
            check(!blue.await(s->s.contains("Order accepted"),350),"Private command reply not broadcast");
            blue.chat("/npc 3 follow");
            check(blue.await(s->s.contains("rejected"),3000),"Enemy command rejected");
            blue.position("red-test","blue",1200,300); // spoof another player's ID; must be ignored
            blue.position("blue-test","red",2100,900); // change locked team; must be rejected
            blue.chat("/npc 3 patrol");
            check(blue.await(s->s.contains("rejected"),3000),"Spoofed identity/team cannot issue friendly command");
            red.chat("/npc 3 patrol");
            check(red.await(s->s.contains("Order accepted: PATROL"),3000),"Original owner still authorized");
            red.chat("/npc 3 undo");
            check(red.await(s->s.contains("undone → HUNT"),3000),"Undo through real chat");
            red.chat("/npc 3 redo");
            check(red.await(s->s.contains("redone → PATROL"),3000),"Redo through real chat");
            blue.chat("/npc 3 undo");
            check(blue.await(s->s.contains("rejected"),3000),"Enemy undo refused");

            Combat combat=(Combat)field(mediator,"combat");
            @SuppressWarnings("unchecked")
            java.util.Map<String,Fighter> fighters=(java.util.Map<String,Fighter>)field(combat,"fighters");
            Fighter redF=fighters.get("red-test");
            synchronized(combat) {
                redF.clearRewindHistory();
                redF.remember(System.nanoTime()-5_000_000_000L);
                redF.x=450; redF.health=redF.maxHealth/2;
                redF.addRewindCharge();
            }
            blue.send("{\"type\":\"useRewind\",\"id\":\"red-test\"}");
            check(!red.await(s->s.contains("\"type\":\"rewind\""),150),"Spoofed rewind refused");
            red.send("{\"type\":\"useRewind\",\"id\":\"red-test\",\"hp\":99999}");
            check(red.await(s->s.contains("\"type\":\"rewind\"")&&s.contains("\"target\":\"red-test\""),3000),"Owner gets rewind");
            check(blue.await(s->s.contains("\"type\":\"rewind\"")&&s.contains("\"target\":\"red-test\""),3000),"Other client sees rewind");
            red.position("red-test","red",450,600); // stale epoch omitted
            Thread.sleep(100);
            synchronized(combat) {
                check(redF.x==300 && redF.health==redF.maxHealth && redF.rewindCharges==0,"Stale network position discarded");
            }
            System.out.println("WebSocket chat, command authorization and rewind checks passed.");
        }finally{
            if(red!=null)red.closeBlocking();
            if(blue!=null)blue.closeBlocking();
            server.stop(1000);
        }
    }
}
