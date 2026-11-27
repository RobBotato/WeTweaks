package dev.wetweaks.client;

/**
 * Decides when EvergreenHUD's spacebar should show a "repress" while NoJumpDelay is on.
 *
 * <p>It runs a shadow copy of vanilla 1.8.9's jump cooldown (LivingEntity.jumpingCooldown) for
 * the local player, fed with the real inputs, using vanilla's own rules from mobTick():
 * <ul>
 *   <li>at the start of every tick it counts down by 1;</li>
 *   <li>a jump from the ground sets it to 10;</li>
 *   <li>a tick where jump isn't held resets it to 0.</li>
 * </ul>
 * Under vanilla, holding jump through a landing while this is above 0 makes you wait on the
 * ground; the only way to jump sooner is to release jump for a tick (which resets it) and press
 * again. NoJumpDelay skips that, so those are exactly the ticks where a real player would have
 * had to repress, and the only ticks where the display shows one.
 *
 * <p>Timing: at the end of tick T-1 the player is on the ground, holding jump, and the shadow
 * cooldown will still be above 0 after tick T's countdown, so NJD will jump on tick T where vanilla
 * would not. The spacebar shows released from then until the end of tick T (one tick, 50 ms),
 * then pressed again, which is the shortest repress vanilla accepts.
 */
public final class NjdRepressDisplay {
    private static int shadowCooldown;
    private static volatile boolean showRelease;
    /** Set when the local player's ground jump fires; consumed once per client tick. */
    private static boolean jumpedSinceRead;

    private NjdRepressDisplay() {}

    /**
     * Called at the end of the local player's mobTick().
     *
     * @param jumpedThisTick whether vanilla's ground jump fired this tick (it sets jumpingCooldown to 10)
     */
    public static void onLocalPlayerTick(boolean njdOn, boolean jumping, boolean jumpedThisTick,
                                         boolean onGround, boolean inWater, boolean inLava) {
        if (!njdOn) {
            shadowCooldown = 0;
            showRelease = false;
            return;
        }
        if (shadowCooldown > 0) shadowCooldown--;
        if (jumpedThisTick) jumpedSinceRead = true;
        if (jumping) {
            if (jumpedThisTick) shadowCooldown = 10;
        } else {
            shadowCooldown = 0;
        }
        // Vanilla's ground-jump branch needs: jump held, not in water/lava, on the ground, cooldown 0.
        // Next tick counts the shadow down by 1 first, hence "> 1".
        showRelease = jumping && onGround && !inWater && !inLava && shadowCooldown > 1;
    }

    /** True while the spacebar should be drawn released for a repress. */
    public static boolean showRelease() {
        return showRelease;
    }

    /** The shadow cooldown after the latest player tick (vanilla's value if NJD weren't on). */
    public static int shadowCooldown() {
        return shadowCooldown;
    }

    /** Whether a ground jump fired since the last call; resets the flag. */
    public static boolean consumeJumped() {
        boolean jumped = jumpedSinceRead;
        jumpedSinceRead = false;
        return jumped;
    }

    public static void reset() {
        shadowCooldown = 0;
        showRelease = false;
        jumpedSinceRead = false;
    }
}
