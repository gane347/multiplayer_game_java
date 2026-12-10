package shared.map;

import java.awt.Color;

import shared.map.visitor.MapObjectVisitor;

import shared.tank.Tank;

public final class TankMapObjectAdapter extends MapObject {
    private final Tank tank;

    public TankMapObjectAdapter(Tank tank, int x, int y) {
        super(x, y, tank.getSize(), tank.getSize()); //sets MapObject data
        this.tank = tank;
    }

    public Tank getTank() {
        return tank;
    }

    @Override
    public Color getColor() {
        return tank.getColor();
    }

    @Override
    public void accept(MapObjectVisitor visitor) {
        visitor.visitTank(this);
    }
}
