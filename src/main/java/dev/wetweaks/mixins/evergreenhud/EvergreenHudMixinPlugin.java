package dev.wetweaks.mixins.evergreenhud;

import dev.wetweaks.client.EvergreenCompat;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Applies the EvergreenHUD mixins only when {@link EvergreenCompat} says they fit; all or none. */
public final class EvergreenHudMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("WeTweaks");

    @Override
    public void onLoad(String mixinPackage) {
        String warning = EvergreenCompat.warning();
        if (warning != null) LOGGER.warn("EvergreenHUD hooks disabled. {}", warning);
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return EvergreenCompat.compatible();
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
