package dev.wetweaks.client.predict;

import dev.wetweaks.client.NjdRepressDisplay;
import dev.wetweaks.client.WeTweaksConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Decides what EvergreenHUD's spacebar shows while NoJumpDelay is on and jump is held, using
 * {@link JumpPredictor} so the artificial repress happens mid-air like a real player's would.
 *
 * <p>Airtime N is counted in ticks from one jump firing to the next; tick 1 is the takeoff tick.
 * Each tick, N = ticks already airborne + ticks until the predicted landing jump.
 *
 * <p><b>Held mode</b> (the normal one). If the shadow cooldown says vanilla would force a repress
 * at the predicted landing: held until tick ceil(N/2), released from there, pressed again at
 * tick floor(3N/4) (at least one tick later) and held through the landing jump, which a real
 * player's fresh press wouldn't delay. With no repress needed it stays held.
 *
 * <p><b>Tapped mode</b> (headhits, slab boosts). When the jump fired from the predicted landing is
 * itself 3 ticks or shorter, the current jump releases at ceil(N/2) and does <i>not</i> press
 * again; from the next jump on, the key shows one short tap per jump and is released otherwise.
 * When the next jump is predicted longer again, the tap that starts it stays pressed instead and
 * held mode takes over. If a jump starts in held mode but it and the jump after it are both 3
 * ticks or shorter (e.g. the first jump of a press made inside a headhit), it taps right away.
 *
 * <p><b>Changes mid-flight</b> (aim, a placed block): N is recomputed every tick. If the jump is
 * already past the new halfway point the release starts at once and the press is pulled in so it
 * still lands by touchdown. A release that has started is never cancelled (no flicker). A landing
 * with no warning at all (e.g. a block placed under your feet) falls back to the simple one-tick
 * repress of {@link NjdRepressDisplay}.
 *
 * <p>Anything the predictor can't handle (water, ladders, flying...) also defers to that simple logic.
 */
public final class NjdSpacebar {
    /** Second-jump airtime at or below this switches to tapped mode (headhit 3 ticks, grind headhit 2). */
    public static final int SHORT_AIRTIME = 3;

    private enum Mode { HELD, TAPPED }

    private enum Phase { BEFORE_RELEASE, RELEASED, PRESSED_AGAIN }

    /** What the spacebar shows until the next client tick. */
    private enum Show { DEFER, PRESSED, RELEASED, TAP }

    private static JumpPredictor.Prediction latest;

    private static boolean tracking;      // a jump fired while this hold has been going
    private static Mode mode = Mode.HELD; // mode of the jump in the air now
    private static Mode nextMode = Mode.HELD;
    private static int airTicks;          // ticks since takeoff, 1 at the end of the takeoff tick
    private static Phase phase = Phase.BEFORE_RELEASE;
    private static int releaseStart;
    private static long jumpNanos;
    private static volatile Show show = Show.DEFER;

    private NjdSpacebar() {}

    /** Latest prediction (null when none); also read by the debug box. */
    public static JumpPredictor.Prediction latestPrediction() {
        return latest;
    }

    /** Client tick end: the player has moved and the shadow cooldown is up to date. */
    public static void onClientTick() {
        boolean jumped = NjdRepressDisplay.consumeJumped();
        LocalPlayer player = Minecraft.getInstance().player;
        boolean jumpHeld = player != null && player.input != null && player.input.jumping;
        if (!WeTweaksConfig.NoJumpDelay.INSTANCE.getEnabled() || !jumpHeld) {
            latest = null;
            reset();
            return;
        }
        latest = JumpPredictor.predict(player);

        if (jumped) {
            // The mode for this jump was decided while flying toward it; a fresh hold starts held.
            mode = tracking ? nextMode : Mode.HELD;
            tracking = true;
            airTicks = 0;
            phase = Phase.BEFORE_RELEASE;
            jumpNanos = System.nanoTime();
        }
        if (!tracking) {
            show = Show.DEFER;
            return;
        }
        airTicks++;

        if (player.onGround) {
            show = onGroundShow();
        } else if (latest == null) {
            show = Show.DEFER;
        } else {
            show = airborneShow(latest);
        }
    }

    private static Show airborneShow(JumpPredictor.Prediction p) {
        int next = p.nextAirtime();
        nextMode = next > 0 && next <= SHORT_AIRTIME ? Mode.TAPPED : Mode.HELD;
        int n = airTicks + p.ticksUntilJump();

        // Starting already inside a headhit/slab boost (e.g. the first jump of a fresh press):
        // this jump and the next are both short, so there is no long jump to transition on.
        // Tap right away, decided on the takeoff tick so the tap lines up with this jump.
        if (mode == Mode.HELD && airTicks == 1 && n <= SHORT_AIRTIME && nextMode == Mode.TAPPED) {
            mode = Mode.TAPPED;
        }
        if (mode == Mode.TAPPED) return Show.TAP;

        int tick = airTicks + 1;          // the airtime tick being shown until the next client tick
        int releaseAt = (n + 1) / 2;
        // Vanilla would still be on cooldown when the predicted landing jump fires.
        boolean repressNeeded = NjdRepressDisplay.shadowCooldown() - p.ticksUntilJump() > 0;
        boolean entersTapped = nextMode == Mode.TAPPED;

        if (phase == Phase.BEFORE_RELEASE && (repressNeeded || entersTapped) && tick >= releaseAt) {
            phase = Phase.RELEASED;
            releaseStart = tick;
        }
        if (phase == Phase.RELEASED && !entersTapped) {
            int pressAt = Math.max(releaseStart + 1, Math.max(releaseAt + 1, (3 * n) / 4));
            pressAt = Math.min(pressAt, n + 1); // n + 1 = the landing jump itself
            if (tick >= pressAt) phase = Phase.PRESSED_AGAIN;
        }
        return phase == Phase.RELEASED ? Show.RELEASED : Show.PRESSED;
    }

    /** On the ground at tick end: the landing jump fires next tick. */
    private static Show onGroundShow() {
        if (mode == Mode.TAPPED) return Show.TAP;
        if (nextMode == Mode.TAPPED) return Show.RELEASED; // entering tapped: no early press
        return switch (phase) {
            case RELEASED -> Show.RELEASED;
            case PRESSED_AGAIN -> Show.PRESSED;
            // No mid-air repress happened (landed without warning): simple one-tick repress.
            case BEFORE_RELEASE -> NjdRepressDisplay.showRelease() ? Show.RELEASED : Show.PRESSED;
        };
    }

    private static void reset() {
        tracking = false;
        mode = Mode.HELD;
        nextMode = Mode.HELD;
        phase = Phase.BEFORE_RELEASE;
        airTicks = 0;
        show = Show.DEFER;
    }

    /**
     * The 0/1 fade target EvergreenHUD should use for the spacebar this frame.
     *
     * @param realTarget what EvergreenHUD computed from the real key (1 = held)
     */
    public static float displayTarget(float realTarget) {
        if (realTarget <= 0f || !WeTweaksConfig.NoJumpDelay.INSTANCE.getEnabled()) return realTarget;
        return switch (show) {
            case PRESSED -> 1f;
            case RELEASED -> 0f;
            case TAP -> System.nanoTime() - jumpNanos < WeTweaksConfig.NoJumpDelay.INSTANCE.getTapPulseMs() * 1_000_000L ? 1f : 0f;
            case DEFER -> NjdRepressDisplay.showRelease() ? 0f : realTarget;
        };
    }
}
