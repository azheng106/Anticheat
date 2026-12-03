package org.example.azheng.anticheat.prediction;

import java.util.ArrayList;
import java.util.List;

/**
 * One guess at what the player did this tick: which movement keys were held, whether
 * they jumped, sprinted or were using an item, and how many sprint-hits slowed them.
 * The server never sees these directly, so the engine tries every legal combination.
 */
public final class Input {
    /** W = 1, S = -1. */
    public final int forward;
    /** A = 1, D = -1 (left is positive in the 1.8 client). */
    public final int strafe;
    public final boolean jump;
    public final boolean sprint;
    /** Blocking, eating, drinking or drawing a bow: input is multiplied by 0.2. */
    public final boolean useItem;
    /** Each hit on a player while sprinting multiplies horizontal motion by 0.6. */
    public final int hitSlowdowns;

    public Input(int forward, int strafe, boolean jump, boolean sprint, boolean useItem, int hitSlowdowns) {
        this.forward = forward;
        this.strafe = strafe;
        this.jump = jump;
        this.sprint = sprint;
        this.useItem = useItem;
        this.hitSlowdowns = hitSlowdowns;
    }

    /**
     * Every input a vanilla client could have produced this tick.
     *
     * Sprint is only legal while moving forward without using an item or sneaking: the
     * client stops sprinting before it moves when its forward input (after the 0.3 sneak
     * and 0.2 item multipliers) is below 0.8. So a sprint-speed match while strafing
     * sideways or blocking is impossible for a vanilla client (omni-sprint / keep-sprint).
     *
     * The order matters when several inputs give the same result (for example "no keys"
     * with and without an item in use): the first one wins, so the plain inputs come first.
     */
    public static List<Input> candidates(boolean onGround, boolean sneaking, int attacks) {
        List<Input> out = new ArrayList<>();
        int maxHits = Math.min(attacks, 3);
        boolean[] noYes = {false, true};
        int[] dirs = {0, 1, -1};

        for (boolean use : noYes) {
            for (int forward : dirs) {
                for (int strafe : dirs) {
                    for (boolean jump : noYes) {
                        if (jump && !onGround) continue;
                        for (boolean sprint : noYes) {
                            if (sprint && (forward != 1 || use || sneaking)) continue;
                            for (int hits = 0; hits <= maxHits; hits++) {
                                out.add(new Input(forward, strafe, jump, sprint, use, hits));
                            }
                        }
                    }
                }
            }
        }
        return out;
    }

    /** Keys as the player would press them, e.g. "W A", or "-" for none. */
    public String keys() {
        StringBuilder sb = new StringBuilder();
        if (forward == 1) sb.append("W ");
        if (forward == -1) sb.append("S ");
        if (strafe == 1) sb.append("A ");
        if (strafe == -1) sb.append("D ");
        if (sb.length() == 0) return "-";
        return sb.toString().trim();
    }

    /** Keys plus the non-key parts, e.g. "W A sprint jump". */
    public String describe() {
        StringBuilder sb = new StringBuilder(keys());
        if (sprint) sb.append(" sprint");
        if (jump) sb.append(" jump");
        if (useItem) sb.append(" use");
        if (hitSlowdowns > 0) sb.append(" hit x").append(hitSlowdowns);
        return sb.toString();
    }

    @Override
    public String toString() {
        return describe();
    }
}
