package client;

import java.lang.reflect.Field;

public final class SessionMementoTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    public static void main(String[] args) throws Exception {
        Session session=Session.getInstance();
        Field id=Session.class.getDeclaredField("playerId");
        id.setAccessible(true); id.set(session,"me");
        session.update("{\"type\":\"inventory\",\"target\":\"me\",\"medkits\":2,\"rewinds\":1}");
        check(session.getMedkits()==2 && session.getRewindCharges()==1,"Inventory packet");
        session.update("{\"type\":\"rewind\",\"target\":\"me\",\"px\":300,\"py\":600,\"hp\":75,\"max\":100,\"hull\":1.25,\"turret\":2.5,\"epoch\":1}");
        check(session.getMyX()==300 && session.getMyY()==600,"Local position restored");
        check(session.getHullAngle()==1.25 && session.getTurretAngle()==2.5,"Local rotation restored");
        check(session.getMyHealth().hp()==75,"Local HP restored");
        session.update("{\"type\":\"inventory\",\"target\":\"me\",\"medkits\":2,\"rewinds\":0}");
        check(session.getMedkits()==2 && session.getRewindCharges()==0,"Charge consumed; medkits unchanged");
        session.update("{\"type\":\"artifactSpawn\",\"artifactId\":\"r1\",\"kind\":\"rewind\",\"x\":500,\"y\":700}");
        check(session.getArtifacts().stream().anyMatch(a->a.getType().equals("rewind")),"Client recognizes rewind pickup");
        System.out.println("Client rewind and inventory synchronization checks passed.");
    }
}
