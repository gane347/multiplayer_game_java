package shared.map.visitor;

import shared.artifact.Artifact;
import shared.map.Base;
import shared.map.GroundObject;
import shared.map.RespawnBeacon;
import shared.map.TankMapObjectAdapter;
import shared.map.Wall;

public interface MapObjectVisitor {
    void visitWall(Wall wall);

    void visitBase(Base base);

    void visitRespawnBeacon(RespawnBeacon beacon);

    void visitGroundObject(GroundObject ground);

    default void visitArtifact(Artifact artifact) {
    }

    default void visitTank(TankMapObjectAdapter tank) {
    }
}
