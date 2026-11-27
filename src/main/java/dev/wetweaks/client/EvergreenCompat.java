package dev.wetweaks.client;

import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.metadata.CustomValue;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.service.MixinService;

/**
 * Decides whether WeTweaks's EvergreenHUD hooks (Keystrokes spacebar, RMB flicker, CPS) can be applied.
 *
 * <p>Two checks, both needed:
 * <ol>
 *   <li>the installed EvergreenHUD is in the supported range (from WeTweaks's fabric.mod.json,
 *       which gets it from gradle.properties);</li>
 *   <li>the EvergreenHUD methods and calls the hooks target are really there, so a patch release
 *       that reshuffles them is caught too.</li>
 * </ol>
 * If either fails, none of the EvergreenHUD hooks are applied (the game still starts, NoJumpDelay
 * and FastPlace still work) and the WeTweaks card shows {@link #warning()}.
 *
 * <p>Reads class bytes without loading the classes, so it is safe to run while mixins are being
 * set up. Holds no Minecraft references for the same reason.
 */
public final class EvergreenCompat {
    private static final String KEYSTROKES = "org.polyfrost.evergreenhud.client.hud.keystrokes.KeystrokesHud";
    private static final String CPS = "org.polyfrost.evergreenhud.client.hud.CpsHud";
    private static final String POLL_TO_DESC =
            "(Lorg/polyfrost/evergreenhud/client/hud/keystrokes/KeystrokesHud;Lkotlin/jvm/internal/Ref$BooleanRef;FLorg/polyfrost/evergreenhud/client/hud/keystrokes/KeyFade;F)V";
    private static final String POLL_CPS_DESC =
            "(Lkotlin/jvm/internal/Ref$BooleanRef;JLjava/util/ArrayList;Landroidx/compose/runtime/MutableState;)V";

    private static Result result;

    /** Outcome, with the strings the warning needs. */
    public record Result(boolean compatible, String wetweaksVersion, String supportedLabel,
                         String installedVersion, boolean versionInRange) {}

    private EvergreenCompat() {}

    public static synchronized Result get() {
        if (result == null) result = check();
        return result;
    }

    public static boolean compatible() {
        return get().compatible();
    }

    /** Warning text for the WeTweaks card, or null when everything is compatible. */
    public static String warning() {
        Result r = get();
        if (r.compatible()) return null;
        String why = r.versionInRange()
                ? "This EvergreenHUD build changed the parts of Keystrokes and CPS that WeTweaks hooks into."
                : "That version isn't supported by this WeTweaks.";
        return "WeTweaks " + r.wetweaksVersion() + " supports EvergreenHUD " + r.supportedLabel()
                + ". You have EvergreenHUD " + r.installedVersion() + ". " + why
                + " The spacebar, RMB and CPS display changes are off until WeTweaks is updated."
                + " NoJumpDelay and FastPlace still work.";
    }

    private static Result check() {
        FabricLoader loader = FabricLoader.getInstance();
        ModContainer wetweaks = loader.getModContainer("wetweaks").orElse(null);
        String wetweaksVersion = wetweaks == null ? "?" : wetweaks.getMetadata().getVersion().getFriendlyString();
        String range = custom(wetweaks, "wetweaks:evergreenhud_range", "*");
        String label = custom(wetweaks, "wetweaks:evergreenhud_label", range);

        ModContainer egh = loader.getModContainer("evergreenhud").orElse(null);
        if (egh == null) return new Result(false, wetweaksVersion, label, "not installed", false);
        Version installed = egh.getMetadata().getVersion();

        boolean inRange;
        try {
            inRange = VersionPredicate.parse(range).test(installed);
        } catch (Exception e) {
            inRange = false;
        }
        boolean structureOk = inRange && targetsPresent();
        return new Result(inRange && structureOk, wetweaksVersion, label, installed.getFriendlyString(), inRange);
    }

    private static String custom(ModContainer mod, String key, String fallback) {
        if (mod == null) return fallback;
        CustomValue value = mod.getMetadata().getCustomValue(key);
        return value == null ? fallback : value.getAsString();
    }

    /** The exact methods and calls the EvergreenHUD mixins inject into. */
    private static boolean targetsPresent() {
        try {
            ClassNode keystrokes = MixinService.getService().getBytecodeProvider().getClassNode(KEYSTROKES);
            ClassNode cps = MixinService.getService().getBytecodeProvider().getClassNode(CPS);
            return calls(method(keystrokes, "update$poll"), KEYSTROKES, "update$pollTo", POLL_TO_DESC) >= 1
                    && calls(method(keystrokes, "update"), KEYSTROKES, "update$pollCps", POLL_CPS_DESC) >= 2
                    && calls(method(cps, "getText"), "java.util.ArrayList", "size", "()I") >= 2;
        } catch (Throwable t) {
            return false;
        }
    }

    private static MethodNode method(ClassNode node, String name) {
        for (MethodNode m : (List<MethodNode>) node.methods) {
            if (m.name.equals(name)) return m;
        }
        return null;
    }

    private static int calls(MethodNode method, String owner, String name, String desc) {
        if (method == null) return 0;
        String internalOwner = owner.replace('.', '/');
        int count = 0;
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof MethodInsnNode call && call.owner.equals(internalOwner)
                    && call.name.equals(name) && call.desc.equals(desc)) {
                count++;
            }
        }
        return count;
    }
}
