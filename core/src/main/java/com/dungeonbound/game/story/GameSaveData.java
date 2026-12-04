package com.dungeonbound.game.story;

/**
 * Serializable account progress. Kept separate from transient combat/animation state.
 */
public class GameSaveData {
    public int dungeonStage, playerLevel, xp, maxHp, attack, magicAttack, coins, enemiesDefeated;
    public float hp, mp, playerX, playerY;
    public boolean tutorialMap, named, questReceived, questSeen, rewardClaimed, scrollGiven;
    public boolean followedGuide, exploredDungeon, firstEncounterReady, journeyStarted, journeyArea, journeyContinue;
    public boolean merchantStarted, merchantBought, merchantKills, merchantClaimed;
    public int merchantKillStart;
    public boolean hunterStarted, hunterKills, hunterBoss, hunterClaimed;
    public int hunterKillStart;
    public String playerName = "Bayani", difficulty = "Intermediate";
    public String[] itemNames;
    public int[] itemCounts;
}
