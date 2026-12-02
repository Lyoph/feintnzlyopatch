package dev.feintclient.core.client.util;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import dev.feintclient.core.client.cosmetic.PetsAccess;
import dev.feintclient.core.client.hud.Notifications;
import dev.feintclient.core.client.modules.cosmetic.Previewable;
import dev.feintclient.core.client.render.Fx;
import dev.feintclient.core.client.render.FxSource;
import dev.feintclient.core.client.render.GlowUser;
import dev.feintclient.core.client.render.HudSource;
import dev.feintclient.core.client.render.Projection;
import dev.feintclient.core.client.render.SwingAnimator;
import dev.feintclient.core.client.render.SnowSource;
import dev.feintclient.core.client.render.SnowVolume;
import dev.feintclient.core.client.render.snow.SnowDrifts;
import dev.feintclient.core.module.LazyPayloadModule;
import dev.feintclient.core.module.Module;

public final class ModuleBridges {
	private ModuleBridges() {
	}

	public static void emit(Module module, Fx fx, float partial) {
		FxSource source = implementation(module, FxSource.class);
		if (source != null) {
			source.emit(fx, partial);
		}
	}

	public static void renderHud(Module module, GuiGraphics graphics, DeltaTracker delta, Projection projection) {
		HudSource source = implementation(module, HudSource.class);
		if (source != null) {
			source.render(graphics, delta, projection);
		}
	}

	public static boolean applySwing(Module module, PoseStack pose, HumanoidArm arm, float swing, ItemStack stack) {
		SwingAnimator animator = implementation(module, SwingAnimator.class);
		return animator != null && animator.applySwing(pose, arm, swing, stack);
	}

	public static boolean glowing(Module module) {
		GlowUser user = implementation(module, GlowUser.class);
		return user != null && user.glowing();
	}

	public static SnowVolume.Settings snowVolume(Module module) {
		SnowSource source = implementation(module, SnowSource.class);
		return source == null ? null : source.snowVolume();
	}

	public static SnowDrifts.Settings driftSettings(Module module) {
		SnowSource source = implementation(module, SnowSource.class);
		return source == null ? null : source.driftSettings();
	}

	public static void renderPetBubble(Module module, GuiGraphics graphics, DeltaTracker delta, Projection projection) {
		PetsAccess pets = implementation(module, PetsAccess.class);
		if (pets != null) {
			pets.renderBubble(graphics, delta, projection);
		}
	}

	public static boolean say(Module module, String title, String detail, Notifications.Kind kind) {
		PetsAccess pets = implementation(module, PetsAccess.class);
		return pets != null && pets.say(title, detail, kind);
	}

	public static boolean preview(Module module, Vec3 at) {
		Previewable previewable = implementation(module, Previewable.class);
		if (previewable == null) {
			return false;
		}
		previewable.preview(at);
		return true;
	}

	public static boolean previewable(Module module) {
		return implementation(module, Previewable.class) != null;
	}

	private static <T> T implementation(Module module, Class<T> type) {
		Module candidate = module instanceof LazyPayloadModule lazy ? lazy.implementationIfLoaded() : module;
		return type.isInstance(candidate) ? type.cast(candidate) : null;
	}
}
