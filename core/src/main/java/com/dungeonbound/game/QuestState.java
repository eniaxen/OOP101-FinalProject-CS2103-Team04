package com.dungeonbound.game;

/** Story / quest / money state for the Chapter 1 tutorial. coins == the pesos shown in the HUD. */
public class QuestState {
    public static final int STARTER_REWARD = 100;   // pesos, enough to buy the Itak

    public String playerName = "Bayani";            // replaces "Player_Name" in the dialogue (typed by the player in the intro)
    public boolean named = false;                   // true once the player typed a name (the tab shows "???" before that)
    public String difficulty = "Beginner";          // set by the Guide's difficulty question (not used by gameplay yet)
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

    public PlayerStats stats;                       // optional: quest progress gives XP

    public void receiveQuest() { questReceived = true; questSeen = false; }

    /** NEW badge: a quest exists but was never opened. */
    public boolean hasNewBadge() { return questReceived && !questSeen; }

    public boolean canClaim() { return questReceived && !rewardClaimed; }

    public int claimReward() {
        if (!canClaim()) return 0;
        rewardClaimed = true;
        coins += STARTER_REWARD;
        return STARTER_REWARD;
    }

    public boolean allObjectivesDone() { return followedGuide && exploredDungeon && firstEncounterReady; }

    /** The Quest System hands over the next quest. The NEW badge shows again (questSeen = false). */
    public void startJourney() {
        if (journeyStarted) return;
        journeyStarted = true; questSeen = false;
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
    }

    /** idx: 0 = Follow the Guide, 1 = Explore the Dungeon, 2 = Prepare for the first fight. Gives XP once. */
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
