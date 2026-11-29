package com.dungeonbound.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

public enum Lang {

    TL("tl", "Sandaling Pahinga", "NAKATIGIL",
            "Ipagpatuloy", "Mga Gamit", "Talaan ng Nilalang", "Mga Setting", "Bumalik sa Simula"),
    EN("en", "Taking a Break", "PAUSED",
            "Resume", "Items", "Creature Lore", "Settings", "Back to Start");
    ;
    // Localized strings used by DialogueRunner, StoryDirector, and ShopView
    public static String t(String key) {
        boolean tl = isTL();
        switch (key) {
            case "dlg.enter": return "[Enter] OK";
            case "dlg.name_hint": return tl ? "Ilagay ang iyong pangalan..." : "Enter your name...";
            case "dlg.nick_hint": return tl ? "Ilagay ang iyong palayaw..." : "Enter your nickname...";
            case "npc.talk": return tl ? "[E] Kausapin" : "[E] Talk";
            case "shop.title": return "BLACK MARKET";
            case "shop.buy_btn": return tl ? "BILI" : "BUY";
            case "shop.sell_btn": return tl ? "BENTA" : "SELL";
            case "shop.back": return tl ? "[X / ESC] Bumalik" : "[X / ESC] Back";
            case "shop.soon": return tl ? "Malapit na!" : "Coming soon!";
            case "shop.nomoney": return tl ? "Kulang ang pesos!" : "Not enough pesos!";
            case "shop.bought": return tl ? "Nabili: " : "Bought: ";
            case "shop.noitem": return tl ? "Walang " : "No ";
            case "shop.sold": return tl ? "Nabenta: " : "Sold: ";
            case "shop.total": return tl ? "Kabuuan: \u20B1" : "Total: \u20B1";
            case "shop.sell": return tl ? " (benta)" : " (sell)";
            case "shop.owned": return tl ? " meron" : " owned";
            case "shop.pesos": return "Pesos: \u20B1";
            case "shop.req_prefix": return tl ? "Kailangan: " : "Need: ";
            case "shop.kills": return tl ? "Talo" : "Kills";
            default: return key;
        }
    }

    public final String code;
    public final String title;
    public final String tag;
    public final String[] items;

    Lang(String code, String title, String tag, String... items) {
        this.code = code;
        this.title = title;
        this.tag = tag;
        this.items = items;
    }

    public static Lang fromCode(String code, Lang fallback) {
        for (Lang l : values()) if (l.code.equalsIgnoreCase(code)) return l;
        return fallback;
    }

    public static Lang get() {
        Preferences prefs = Gdx.app.getPreferences("dungeonbound_settings");
        String code = prefs.getString("language", "TL");
        return "EN".equalsIgnoreCase(code) ? EN : TL;
    }

    public static boolean isTL() {
        return get() == TL;
    }
}
