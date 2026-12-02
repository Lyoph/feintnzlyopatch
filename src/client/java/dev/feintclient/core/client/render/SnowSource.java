package dev.feintclient.core.client.render;

import dev.feintclient.core.client.render.snow.SnowDrifts;

public interface SnowSource {
	SnowVolume.Settings snowVolume();
	SnowDrifts.Settings driftSettings();
}
