package com.dungeonbound.game.story;
import com.dungeonbound.game.entities.PlayerStats;

/** Story / quest / money state for the Chapter 1 tutorial. coins == the pesos shown in the HUD. */
public class QuestState {
    public static final int STARTER_REWARD = 100;   // pesos, enough to buy the Itak
    public static final int MERCHANT_REWARD = 75;   // 3rd quest reward

    public String playerName = "Bayani";            // replaces "Player_Name" in the dialogue (typed by the player in the intro)
    public boolean named = false;                   // true once the player typed a name (the tab shows "???" before that)
    public String difficulty = "Intermediate";      // default; HUD badge only shows after player chooses in intro
    public int coins = 0;                           // pesos
    public int enemiesDefeated = 0;                 // total enemies defeated (used for progressive shop unlocks)

    public boolean questReceived = false;           // Guide gave the quest
    public boolean questSeen = false;               // player opened the Quest panel at least once
    public boolean rewardClaimed = false;
    public boolean scrollGiven = false;             // Scroll of Black Market unlocked AFTER the claim

    // Objectives of "A New Beginning"
    public boolean followedGuide = false;
    public boolean exploredDungeon = false;
    public boolean firstEncounterReady = false;     // set when the first enemy is defeated

    // 2nd quest "A Journey Without a Guide": given by the Quest System after Norsh leaves (no reward, 2 objectives)
    public boolean journeyStarted = false;
    public boolean journeyArea = false;             // Explore the next Dungeon Area
    public boolean journeyContinue = false;         // Continue your journey (win a fight in that area)

    // 3rd quest "Path of the Merchant": after journey is done — buy from shop + defeat foes
    public boolean merchantStarted = false;
    public boolean merchantBought = false;          // bought any item from Leo's shop
    public boolean merchantKills = false;           // defeated enough enemies after the quest starts
    public boolean merchantClaimed = false;
    public int merchantKillStart = 0;               // enemiesDefeated snapshot when quest starts
    public static final int MERCHANT_KILL_NEED = 5;

    // 4th quest "Hunter of the Dark": after merchant is claimed — clear more foes deeper in
    public boolean hunterStarted = false;
    public boolean hunterKills = false;
    public boolean hunterBoss = false;              // defeat any stage boss (Aswang+)
    public boolean hunterClaimed = false;
    public int hunterKillStart = 0;
    public static final int HUNTER_KILL_NEED = 8;
    public static final int HUNTER_REWARD = 120;

    public PlayerStats stats;                       // optional: quest progress gives XP

    public void receiveQuest() { questReceived = true; questSeen = false; }

    /** NEW badge: a quest exists but was never opened. */
    public boolean hasNewBadge() {
        if (hunterStarted && !hunterClaimed && !questSeen) return true;
        if (merchantStarted && !merchantClaimed && !questSeen) return true;
        if (journeyStarted && !(journeyArea && journeyContinue) && !questSeen) return true;
        return questReceived && !questSeen;
    }

    /**
     * Claim is only allowed when every objective of the active claimable quest is done
     * and the reward has not been taken yet.
     */
    public boolean canClaim() {
        if (hunterStarted && !hunterClaimed) {
            return hunterKills && hunterBoss;
        }
        if (merchantStarted && !merchantClaimed) {
            return merchantBought && merchantKills;
        }
        // Starter quest: all three objectives required (cannot claim early)
        return questReceived && !rewardClaimed && allObjectivesDone();
    }

    public int claimReward() {
        if (hunterStarted && !hunterClaimed && hunterKills && hunterBoss) {
            hunterClaimed = true;
            coins += HUNTER_REWARD;
            if (stats != null) stats.addXp(PlayerStats.XP_QUEST_COMPLETE, "quest complete");
            return HUNTER_REWARD;
        }
        if (merchantStarted && !merchantClaimed && merchantBought && merchantKills) {
            merchantClaimed = true;
            coins += MERCHANT_REWARD;
            if (stats != null) stats.addXp(PlayerStats.XP_QUEST_COMPLETE, "quest complete");
            startHunterPath(); // 4th quest unlocks after merchant claim
            return MERCHANT_REWARD;
        }
        if (!questReceived || rewardClaimed || !allObjectivesDone()) return 0;
        rewardClaimed = true;
        coins += STARTER_REWARD;
        return STARTER_REWARD;
    }

    /** Starter quest claim needs Follow + Explore only (first fight happens AFTER claim in the story). */
    public boolean allObjectivesDone() { return followedGuide && exploredDungeon; }

    public boolean journeyDone() { return journeyStarted && journeyArea && journeyContinue; }

    public boolean merchantDone() { return merchantStarted && merchantBought && merchantKills; }

    /** The Quest System hands over the next quest. The NEW badge shows again (questSeen = false). */
    public void startJourney() {
        if (journeyStarted) return;
        journeyStarted = true; questSeen = false;
    }

    /**
     * After the journey quest is finished, offer the merchant path.
     * Safe to call multiple times; only starts once.
     */
    public void startMerchantPath() {
        if (merchantStarted || !journeyDone()) return;
        merchantStarted = true;
        merchantKillStart = enemiesDefeated;
        questSeen = false;
    }

    /** Call when the player successfully buys anything from the shop. */
    public void onShopPurchase() {
        if (!merchantStarted || merchantBought) return;
        merchantBought = true;
        if (stats != null) stats.addXp(PlayerStats.XP_QUEST_OBJECTIVE, "quest objective");
    }

    /** Call after any enemy defeat so kill objectives can complete. */
    public void onEnemyDefeatedForQuests() {
        if (merchantStarted && !merchantKills) {
            if (enemiesDefeated - merchantKillStart >= MERCHANT_KILL_NEED) {
                merchantKills = true;
                if (stats != null) stats.addXp(PlayerStats.XP_QUEST_OBJECTIVE, "quest objective");
            }
        }
        if (hunterStarted && !hunterKills) {
            if (enemiesDefeated - hunterKillStart >= HUNTER_KILL_NEED) {
                hunterKills = true;
                if (stats != null) stats.addXp(PlayerStats.XP_QUEST_OBJECTIVE, "quest objective");
            }
        }
    }

    /** Call when a stage boss (not tutorial Tiyanak) is defeated. */
    public void onBossDefeatedForQuests() {
        if (!hunterStarted || hunterBoss) return;
        hunterBoss = true;
        if (stats != null) stats.addXp(PlayerStats.XP_QUEST_OBJECTIVE, "quest objective");
    }

    /** 4th quest after Path of the Merchant is claimed. */
    public void startHunterPath() {
        if (hunterStarted || !merchantClaimed) return;
        hunterStarted = true;
        hunterKillStart = enemiesDefeated;
        questSeen = false;
    }

    /** idx: 0 = Explore the next Dungeon Area, 1 = Continue your journey. Only counts after startJourney(). Gives XP once. */
    public void completeJourney(int idx) {
        if (!journeyStarted) return;
        if ((idx == 0 && journeyArea) || (idx == 1 && journeyContinue)) return;
        if (idx == 0) journeyArea = true; else journeyContinue = true;
        if (stats != null) {
            stats.addXp(PlayerStats.XP_QUEST_OBJECTIVE, "quest objective");
            if (journeyArea && journeyContinue) stats.addXp(PlayerStats.XP_QUEST_COMPLETE, "quest complete");
        }
        // Auto-offer 3rd quest once journey is fully done
        if (journeyDone()) startMerchantPath();
    }

    /** idx: 0 = Follow the Guide, 1 = Explore the Dungeon, 2 = first fight (tracked only, not required to claim). */
    public void completeObjective(int idx) {
        boolean already = (idx == 0 && followedGuide) || (idx == 1 && exploredDungeon) || (idx == 2 && firstEncounterReady);
        if (already) return;
        if (idx == 0) followedGuide = true; else if (idx == 1) exploredDungeon = true; else firstEncounterReady = true;
        if (stats != null) {
            stats.addXp(PlayerStats.XP_QUEST_OBJECTIVE, "quest objective");
            if (allObjectivesDone()) stats.addXp(PlayerStats.XP_QUEST_COMPLETE, "quest complete");
        }
    }
}
