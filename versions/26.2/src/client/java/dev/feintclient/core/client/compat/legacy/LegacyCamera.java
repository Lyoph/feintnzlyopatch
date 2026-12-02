package dev.feintclient.core.client.compat.legacy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/** Camera matrices. On 26.x the camera's render state carries them, so these read it directly. */
public final class LegacyCamera {
	private LegacyCamera() {
	}

	public static @Nullable Matrix4f projectionMatrix(CameraRenderState state) {
		return state.projectionMatrix;
	}

	public static @Nullable Matrix4f viewRotationMatrix(CameraRenderState state) {
		return state.viewRotationMatrix;
	}

	public static @Nullable Frustum cullFrustum(CameraRenderState state) {
		return state.cullFrustum;
	}

	public static Matrix4f viewRotationProjection(Matrix4f dest) {
		return Minecraft.getInstance().gameRenderer.mainCamera().getViewRotationProjectionMatrix(dest);
	}

	public static float xRot() {
		return Minecraft.getInstance().gameRenderer.mainCamera().xRot();
	}

	public static float yRot() {
		return Minecraft.getInstance().gameRenderer.mainCamera().yRot();
	}
}