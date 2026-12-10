package server.npc.interpreter;

public enum ConditionExpression implements Expression {
    BASE_UNDER_ATTACK, ENEMY_VISIBLE, ENEMY_IN_RANGE, OUTSIDE_PATROL,
    FOLLOW_ORDER, HUNT_ORDER, CAPTURE_ORDER;
    @Override public boolean interpret(NpcContext c) {
        return switch (this) {
            case BASE_UNDER_ATTACK -> c.baseUnderAttack();
            case ENEMY_VISIBLE -> c.enemyVisible();
            case ENEMY_IN_RANGE -> c.enemyInRange();
            case OUTSIDE_PATROL -> c.outsidePatrol();
            case FOLLOW_ORDER -> c.followOrder();
            case HUNT_ORDER -> c.huntOrder();
            case CAPTURE_ORDER -> c.captureOrder();
        };
    }
}
