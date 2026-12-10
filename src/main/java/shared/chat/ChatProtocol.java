package shared.chat;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Pattern;

public final class ChatProtocol {
    private static final Pattern PACKET = Pattern.compile("\\{\"type\":\"(chat|chatMessage)\",\"text\":\"([A-Za-z0-9+/=]+)\"\\}");
    public static String encode(String type, String text) {
        if (!type.equals("chat") && !type.equals("chatMessage")) throw new IllegalArgumentException("Invalid chat type");
        return "{\"type\":\"" + type + "\",\"text\":\"" +
            Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8)) + "\"}";
    }
    public static String decode(String packet, String type, int maxLength) {
        if (packet.length() > maxLength * 6 + 100) throw new IllegalArgumentException("Chat message too long");
        var m = PACKET.matcher(packet);
        if (!m.matches() || !m.group(1).equals(type)) throw new IllegalArgumentException("Invalid chat packet");
        String text = new String(Base64.getDecoder().decode(m.group(2)), StandardCharsets.UTF_8);
        if (text.isBlank() || text.length() > maxLength) throw new IllegalArgumentException("Invalid chat length");
        return text;
    }
}
