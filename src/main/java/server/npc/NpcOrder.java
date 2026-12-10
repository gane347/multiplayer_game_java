package server.npc;

import shared.map.Base;

public record NpcOrder(Mode mode, String team, String issuer, Base destination) {
    public enum Mode { PATROL, HUNT, FOLLOW, CAPTURE }
}
