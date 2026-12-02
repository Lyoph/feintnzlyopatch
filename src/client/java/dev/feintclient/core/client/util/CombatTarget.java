package dev.feintclient.core.client.util;

import net.minecraft.world.entity.LivingEntity;
// <cheats>
import dev.feintclient.core.client.modules.combat.AimAssist;
import dev.feintclient.core.client.modules.combat.KillAura;
// </cheats>

/**
 * The entity the ported combat modules are fighting, for Feint's target HUD, nametags and Target ESP. The Legit edition
 * has no combat modules, so there it is always null and those fall back to who you last hit (CombatTracker).
 */
public final class CombatTarget {
	private CombatTarget() {
	}

	public static LivingEntity current() {
		LivingEntity t = null;
		// <cheats>
		t = KillAura.isActive() ? KillAura.getTarget() : null;
		if (t == null && AimAssist.isActive()) {
			t = AimAssist.getCurrentTarget();
		}
		// </cheats>
		return t != null && t.isAlive() ? t : null;
	}
}
