package dev.feintclient.core.client.modules.client;

import java.util.IdentityHashMap;
import java.util.Map;
import dev.feintclient.core.client.FeintCoreClient;
import dev.feintclient.core.module.Category;
import dev.feintclient.core.module.Module;
import dev.feintclient.core.setting.BoolSetting;
import dev.feintclient.core.setting.Setting;

/** Turns on the "Legit" switch of every module that has one, and puts each back as it was when turned off. */
public final class AllLegit extends Module {
	private final Map<BoolSetting, Boolean> previous = new IdentityHashMap<>();

	public AllLegit() {
		super("All Legit", Category.CLIENT, "Turns on the Legit option of every module that has one. Turning it off restores each "
				+ "module's previous setting. You can still change modules individually.");
	}

	@Override
	protected void onEnable() {
		var modules = FeintCoreClient.modules();
		if (modules == null) {
			return;
		}
		previous.clear();
		for (Module m : modules.all()) {
			if (m == this) {
				continue;
			}
			for (Setting<?> s : m.allSettings()) {
				if (s instanceof BoolSetting legit && "Legit".equals(s.name())) {
					previous.put(legit, legit.get());
					legit.set(true);
				}
			}
		}
	}

	@Override
	protected void onDisable() {
		previous.forEach(BoolSetting::set);
		previous.clear();
	}
}
