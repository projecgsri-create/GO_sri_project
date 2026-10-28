package com.project.project1.chatmodule;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rider aur Captain ke liye pehle se tay kiye hue (preset) chat messages.
 * Database me sirf "code" aur English text save hota hai. App chaahe to "hi" ya "en" dikha sakti hai.
 * Naya message jodna ho to neeche static block me ek add(...) line badhao.
 */
public final class ChatQuickMessages {

    public record Item(String code, String en, String hi) {}

    private static final Map<String, Item> RIDER = new LinkedHashMap<>();
    private static final Map<String, Item> CAPTAIN = new LinkedHashMap<>();

    static {
        add(RIDER, "COMING", "I'm coming", "मैं आ रहा/रही हूँ");
        add(RIDER, "WAIT_2", "Please wait 2 minutes", "कृपया 2 मिनट रुकिए");
        add(RIDER, "AT_PICKUP", "I'm at the pickup point", "मैं पिकअप पॉइंट पर हूँ");
        add(RIDER, "SEE_MAP", "Please check my location on the map", "कृपया मैप पर मेरी लोकेशन देखें");
        add(RIDER, "CALL_ME", "Please call me", "कृपया मुझे कॉल करें");
        add(RIDER, "THANKS", "Thank you", "धन्यवाद");

        add(CAPTAIN, "ON_WAY", "I'm on my way", "मैं रास्ते में हूँ");
        add(CAPTAIN, "REACHED", "I have reached the pickup point", "मैं पिकअप पॉइंट पर पहुँच गया हूँ");
        add(CAPTAIN, "WAITING", "I'm waiting at the pickup point", "मैं पिकअप पॉइंट पर इंतज़ार कर रहा हूँ");
        add(CAPTAIN, "LATE", "Stuck in traffic, I'll be a little late", "ट्रैफिक में फँसा हूँ, थोड़ी देर होगी");
        add(CAPTAIN, "WHERE_ARE_YOU", "Where are you?", "आप कहाँ हैं?");
        add(CAPTAIN, "CANT_FIND", "I can't find you, please call me", "आप नहीं मिल रहे, कृपया कॉल करें");
        add(CAPTAIN, "THANKS", "Thank you", "धन्यवाद");
    }

    private ChatQuickMessages() {}

    private static void add(Map<String, Item> map, String code, String en, String hi) {
        map.put(code, new Item(code, en, hi));
    }

    /** role = "RIDER" ya "CAPTAIN" */
    public static Map<String, Item> forRole(String role) {
        return "RIDER".equals(role) ? RIDER : CAPTAIN;
    }

    public static List<Item> listFor(String role) {
        return List.copyOf(forRole(role).values());
    }
}
