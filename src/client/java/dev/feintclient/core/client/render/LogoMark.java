package dev.feintclient.core.client.render;

import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix3x2fStack;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import dev.feintclient.core.FeintCore;

public final class LogoMark {
	private static final float UNIT = 128f;
	// Feint's mark: the four-pointed star (in quarters, each wrapping its part of the diamond cut-out) and the ring of arcs.
	private static final float[][] SHAPES = {
			{113.12f, 64f, 104.17f, 62.69f, 99.42f, 61.68f, 96.28f, 60.82f, 93.93f, 60.06f, 92.06f, 59.37f, 90.54f, 58.72f, 89.2f, 58.12f, 88.15f, 57.53f, 87.09f, 57f, 86.13f, 56.49f, 85.29f, 55.99f, 84.56f, 55.49f, 83.75f, 55.05f, 83.17f, 54.55f, 82.52f, 54.1f, 81.92f, 53.66f, 81.3f, 53.24f, 80.79f, 52.78f, 80.26f, 52.35f, 79.77f, 51.9f, 79.27f, 51.47f, 78.75f, 51.06f, 78.32f, 50.58f, 77.79f, 50.21f, 77.42f, 49.68f, 76.94f, 49.25f, 76.53f, 48.73f, 76.02f, 48.33f, 75.65f, 47.74f, 75.22f, 47.21f, 74.76f, 46.7f, 74.25f, 46.25f, 73.9f, 45.48f, 73.4f, 44.94f, 72.9f, 44.36f, 72.51f, 43.44f, 72.01f, 42.71f, 71.51f, 41.87f, 70.98f, 40.97f, 70.41f, 40.09f, 69.86f, 38.86f, 69.26f, 37.58f, 68.61f, 36.07f, 67.89f, 34.44f, 67.13f, 32.22f, 66.27f, 29.32f, 65.28f, 24.96f, 64f, 14.56f, 64f, 41.44f, 64.67f, 43.45f, 65.25f, 44.98f, 65.75f, 46.21f, 66.19f, 47.33f, 66.63f, 48.09f, 67.01f, 48.86f, 67.38f, 49.51f, 67.72f, 50.11f, 68.03f, 50.72f, 68.38f, 51.1f, 68.65f, 51.66f, 68.93f, 52.11f, 69.24f, 52.44f, 69.5f, 52.85f, 69.77f, 53.2f, 70f, 53.61f, 70.3f, 53.86f, 70.53f, 54.23f, 70.81f, 54.5f, 71.11f, 54.73f, 71.41f, 54.97f, 71.66f, 55.26f, 71.9f, 55.56f, 72.13f, 55.87f, 72.44f, 56.1f, 72.74f, 56.34f, 73.03f, 56.59f, 73.27f, 56.89f, 73.5f, 57.19f, 73.93f, 57.37f, 74.14f, 57.7f, 74.5f, 57.94f, 74.8f, 58.23f, 75.15f, 58.5f, 75.61f, 58.74f, 76.01f, 59.03f, 76.4f, 59.33f, 76.9f, 59.62f, 77.4f, 59.94f, 78.01f, 60.25f, 78.49f, 60.62f, 79.14f, 60.99f, 79.91f, 61.37f, 81.04f, 61.76f, 81.91f, 62.24f, 83.15f, 62.75f, 84.93f, 63.31f, 86.25f, 64f},
			{64f, 14.56f, 62.68f, 23.58f, 61.66f, 28.33f, 60.81f, 31.59f, 60.03f, 33.82f, 59.35f, 35.82f, 58.67f, 37.21f, 58.08f, 38.62f, 57.5f, 39.73f, 56.98f, 40.85f, 56.45f, 41.75f, 55.94f, 42.59f, 55.44f, 43.33f, 54.97f, 44.07f, 54.49f, 44.72f, 54.04f, 45.37f, 53.59f, 45.98f, 53.11f, 46.49f, 52.71f, 47.11f, 52.24f, 47.59f, 51.86f, 48.18f, 51.35f, 48.59f, 50.94f, 49.1f, 50.5f, 49.59f, 50.12f, 50.12f, 49.59f, 50.5f, 49.1f, 50.94f, 48.59f, 51.35f, 48.18f, 51.86f, 47.59f, 52.24f, 47.11f, 52.71f, 46.49f, 53.11f, 45.98f, 53.59f, 45.37f, 54.04f, 44.72f, 54.49f, 44.07f, 54.97f, 43.33f, 55.44f, 42.59f, 55.94f, 41.75f, 56.45f, 40.85f, 56.98f, 39.73f, 57.5f, 38.62f, 58.08f, 37.33f, 58.7f, 35.82f, 59.35f, 33.82f, 60.03f, 31.59f, 60.81f, 28.33f, 61.66f, 23.71f, 62.68f, 12.06f, 64f, 41.44f, 64f, 42.82f, 63.31f, 44.6f, 62.73f, 45.96f, 62.22f, 46.9f, 61.75f, 47.84f, 61.33f, 48.61f, 60.94f, 49.33f, 60.58f, 49.99f, 60.25f, 50.36f, 59.86f, 50.98f, 59.58f, 51.37f, 59.24f, 51.87f, 58.98f, 52.22f, 58.66f, 52.62f, 58.39f, 52.98f, 58.11f, 53.39f, 57.87f, 53.7f, 57.6f, 54.07f, 57.37f, 54.35f, 57.08f, 54.58f, 56.77f, 54.87f, 56.51f, 55.12f, 56.21f, 55.42f, 55.97f, 55.74f, 55.74f, 55.97f, 55.42f, 56.21f, 55.12f, 56.51f, 54.87f, 56.77f, 54.58f, 57.08f, 54.35f, 57.37f, 54.07f, 57.6f, 53.7f, 57.84f, 53.34f, 58.11f, 52.98f, 58.39f, 52.62f, 58.66f, 52.22f, 58.98f, 51.87f, 59.24f, 51.37f, 59.58f, 50.98f, 59.86f, 50.36f, 60.25f, 49.99f, 60.58f, 49.33f, 60.94f, 48.61f, 61.33f, 47.84f, 61.75f, 46.9f, 62.22f, 45.96f, 62.73f, 44.6f, 63.31f, 42.82f, 64f, 41.44f},
			{12.06f, 64f, 24.83f, 65.28f, 29.2f, 66.28f, 32.22f, 67.13f, 34.44f, 67.89f, 35.94f, 68.63f, 37.58f, 69.26f, 38.86f, 69.86f, 40.09f, 70.41f, 40.97f, 70.98f, 41.87f, 71.51f, 42.71f, 72.01f, 43.44f, 72.51f, 44.25f, 72.95f, 44.94f, 73.4f, 45.48f, 73.9f, 46.08f, 74.34f, 46.7f, 74.76f, 47.21f, 75.22f, 47.74f, 75.65f, 48.33f, 76.02f, 48.73f, 76.53f, 49.25f, 76.94f, 49.68f, 77.42f, 50.12f, 77.88f, 50.58f, 78.32f, 51.06f, 78.75f, 51.47f, 79.27f, 51.9f, 79.77f, 52.35f, 80.26f, 52.78f, 80.79f, 53.24f, 81.3f, 53.66f, 81.92f, 54.1f, 82.52f, 54.55f, 83.17f, 55f, 83.87f, 55.49f, 84.56f, 55.99f, 85.29f, 56.49f, 86.13f, 57f, 87.09f, 57.53f, 88.15f, 58.12f, 89.2f, 58.72f, 90.54f, 59.37f, 92.06f, 60.04f, 94.05f, 60.82f, 96.28f, 61.68f, 99.42f, 62.69f, 104.17f, 64f, 115.62f, 64f, 86.75f, 63.31f, 85.05f, 62.75f, 83.15f, 62.24f, 81.91f, 61.76f, 81.04f, 61.37f, 79.91f, 60.99f, 79.14f, 60.61f, 78.55f, 60.25f, 78.01f, 59.94f, 77.4f, 59.62f, 76.9f, 59.33f, 76.4f, 59.03f, 76.01f, 58.74f, 75.61f, 58.5f, 75.15f, 58.23f, 74.8f, 57.94f, 74.5f, 57.7f, 74.14f, 57.37f, 73.93f, 57.19f, 73.5f, 56.89f, 73.27f, 56.59f, 73.03f, 56.34f, 72.74f, 56.1f, 72.44f, 55.87f, 72.13f, 55.56f, 71.9f, 55.26f, 71.66f, 54.97f, 71.41f, 54.73f, 71.11f, 54.5f, 70.81f, 54.07f, 70.63f, 53.86f, 70.3f, 53.5f, 70.06f, 53.2f, 69.77f, 52.85f, 69.5f, 52.39f, 69.26f, 52.11f, 68.93f, 51.66f, 68.65f, 51.1f, 68.38f, 50.72f, 68.03f, 50.11f, 67.72f, 49.51f, 67.38f, 48.86f, 67.01f, 48.09f, 66.63f, 47.33f, 66.19f, 46.21f, 65.75f, 44.98f, 65.25f, 43.45f, 64.67f, 41.44f, 64f},
			{64f, 115.62f, 65.27f, 102.92f, 66.26f, 98.43f, 67.13f, 95.78f, 67.88f, 93.5f, 68.59f, 91.81f, 69.23f, 90.3f, 69.8f, 88.89f, 70.39f, 87.85f, 70.91f, 86.79f, 71.43f, 85.9f, 71.93f, 85.06f, 72.4f, 84.27f, 72.9f, 83.64f, 73.32f, 82.89f, 73.78f, 82.3f, 74.25f, 81.75f, 74.66f, 81.14f, 75.11f, 80.63f, 75.5f, 80.05f, 76.02f, 79.67f, 76.41f, 79.12f, 76.86f, 78.66f, 77.29f, 78.19f, 77.79f, 77.79f, 78.19f, 77.29f, 78.66f, 76.86f, 79.12f, 76.41f, 79.67f, 76.02f, 80.05f, 75.5f, 80.63f, 75.11f, 81.14f, 74.66f, 81.75f, 74.25f, 82.3f, 73.78f, 83f, 73.37f, 83.64f, 72.9f, 84.27f, 72.4f, 85.06f, 71.93f, 85.9f, 71.43f, 86.79f, 70.91f, 87.85f, 70.39f, 88.89f, 69.8f, 90.3f, 69.23f, 91.81f, 68.59f, 93.5f, 67.88f, 95.78f, 67.13f, 98.55f, 66.26f, 102.92f, 65.27f, 113.12f, 64f, 86.25f, 64f, 84.3f, 64.66f, 82.9f, 65.24f, 81.66f, 65.74f, 80.54f, 66.18f, 79.79f, 66.61f, 79.02f, 66.99f, 78.3f, 67.34f, 77.64f, 67.66f, 77.22f, 68.01f, 76.67f, 68.3f, 76.28f, 68.62f, 75.78f, 68.88f, 75.39f, 69.16f, 75.04f, 69.45f, 74.64f, 69.69f, 74.39f, 70f, 74.03f, 70.24f, 73.77f, 70.53f, 73.45f, 70.77f, 73.12f, 71f, 72.84f, 71.26f, 72.55f, 71.5f, 72.3f, 71.78f, 72.04f, 72.04f, 71.78f, 72.3f, 71.5f, 72.55f, 71.26f, 72.84f, 71f, 73.12f, 70.77f, 73.45f, 70.53f, 73.77f, 70.24f, 74.03f, 70f, 74.39f, 69.69f, 74.64f, 69.45f, 75.04f, 69.16f, 75.39f, 68.88f, 75.78f, 68.62f, 76.28f, 68.3f, 76.67f, 68.01f, 77.22f, 67.66f, 77.64f, 67.34f, 78.3f, 66.96f, 78.9f, 66.59f, 79.66f, 66.16f, 80.42f, 65.74f, 81.66f, 65.23f, 82.77f, 64.66f, 84.3f, 64f, 86.75f},
			{115.8f, 51.56f, 115.4f, 50.23f, 114.9f, 48.92f, 114.49f, 47.6f, 113.98f, 46.3f, 113.5f, 45f, 112.99f, 43.71f, 112.44f, 42.43f, 111.8f, 41.2f, 111.19f, 39.96f, 110.54f, 38.73f, 109.81f, 37.55f, 109.16f, 36.33f, 108.36f, 35.19f, 107.6f, 34.04f, 106.85f, 32.87f, 105.97f, 31.8f, 105.11f, 30.71f, 104.18f, 29.69f, 103.27f, 28.65f, 102.37f, 27.59f, 101.36f, 26.64f, 100.41f, 25.63f, 99.35f, 24.73f, 98.31f, 23.82f, 97.29f, 22.89f, 96.2f, 22.03f, 95.13f, 21.15f, 93.96f, 20.4f, 92.81f, 19.64f, 91.67f, 18.84f, 90.51f, 18.08f, 89.27f, 17.46f, 88.1f, 16.7f, 86.83f, 16.14f, 85.57f, 15.56f, 84.34f, 14.9f, 83.05f, 14.38f, 81.74f, 13.9f, 80.44f, 13.39f, 79.11f, 12.98f, 77.77f, 12.6f, 76.47f, 12.08f, 76.01f, 11.97f, 75.78f, 12.97f, 76.23f, 13.07f, 77.51f, 13.59f, 78.82f, 13.96f, 80.13f, 14.37f, 81.4f, 14.86f, 82.68f, 15.34f, 83.95f, 15.84f, 85.15f, 16.5f, 86.39f, 17.07f, 87.64f, 17.61f, 88.78f, 18.36f, 90f, 18.97f, 91.14f, 19.72f, 92.25f, 20.49f, 93.38f, 21.25f, 94.53f, 21.98f, 95.58f, 22.84f, 96.65f, 23.69f, 97.65f, 24.6f, 98.67f, 25.5f, 99.71f, 26.37f, 100.64f, 27.36f, 101.63f, 28.29f, 102.5f, 29.33f, 103.4f, 30.35f, 104.31f, 31.35f, 105.16f, 32.42f, 106.02f, 33.47f, 106.75f, 34.62f, 107.51f, 35.75f, 108.28f, 36.86f, 108.93f, 38.06f, 109.64f, 39.22f, 110.28f, 40.42f, 110.88f, 41.64f, 111.5f, 42.85f, 112.04f, 44.1f, 112.55f, 45.36f, 113.02f, 46.64f, 113.51f, 47.91f, 113.92f, 49.21f, 114.41f, 50.49f, 114.81f, 51.8f},
			{51.99f, 11.97f, 50.65f, 12.36f, 49.3f, 12.73f, 47.96f, 13.13f, 46.66f, 13.63f, 45.36f, 14.16f, 44.07f, 14.66f, 42.81f, 15.26f, 41.51f, 15.77f, 40.29f, 16.44f, 39.05f, 17.07f, 37.86f, 17.8f, 36.66f, 18.5f, 35.48f, 19.23f, 34.31f, 19.99f, 33.17f, 20.78f, 32.09f, 21.65f, 30.95f, 22.45f, 29.88f, 23.33f, 28.78f, 24.19f, 27.8f, 25.17f, 26.79f, 26.14f, 25.81f, 27.12f, 24.91f, 28.18f, 23.94f, 29.17f, 23.04f, 30.23f, 22.17f, 31.32f, 21.28f, 32.39f, 20.51f, 33.55f, 19.73f, 34.7f, 18.98f, 35.87f, 18.21f, 37.02f, 17.51f, 38.23f, 16.8f, 39.43f, 16.17f, 40.67f, 15.58f, 41.93f, 15.02f, 43.21f, 14.49f, 44.5f, 14f, 45.8f, 13.48f, 47.1f, 12.99f, 48.41f, 12.6f, 49.75f, 12.25f, 51.1f, 11.97f, 51.99f, 12.97f, 52.22f, 13.24f, 51.34f, 13.59f, 50.02f, 13.97f, 48.71f, 14.45f, 47.42f, 14.96f, 46.15f, 15.44f, 44.87f, 15.96f, 43.61f, 16.51f, 42.36f, 17.09f, 41.12f, 17.71f, 39.9f, 18.41f, 38.73f, 19.09f, 37.54f, 19.85f, 36.41f, 20.59f, 35.26f, 21.35f, 34.14f, 22.1f, 32.99f, 22.97f, 31.95f, 23.83f, 30.88f, 24.71f, 29.84f, 25.66f, 28.87f, 26.55f, 27.83f, 27.51f, 26.87f, 28.49f, 25.92f, 29.46f, 24.96f, 30.53f, 24.12f, 31.59f, 23.26f, 32.71f, 22.47f, 33.77f, 21.62f, 34.89f, 20.84f, 36.03f, 20.09f, 37.19f, 19.37f, 38.36f, 18.69f, 39.53f, 17.98f, 40.74f, 17.35f, 41.94f, 16.7f, 43.22f, 16.2f, 44.45f, 15.61f, 45.72f, 15.12f, 46.99f, 14.6f, 48.27f, 14.11f, 49.58f, 13.71f, 50.9f, 13.35f, 52.22f, 12.97f},
			{11.97f, 76.01f, 12.36f, 77.35f, 12.85f, 78.67f, 13.25f, 80f, 13.75f, 81.3f, 14.22f, 82.61f, 14.78f, 83.89f, 15.26f, 85.19f, 15.94f, 86.41f, 16.55f, 87.66f, 17.18f, 88.89f, 17.85f, 90.11f, 18.55f, 91.31f, 19.33f, 92.46f, 20.14f, 93.58f, 20.88f, 94.75f, 21.7f, 95.87f, 22.55f, 96.97f, 23.43f, 98.04f, 24.33f, 99.09f, 25.31f, 100.08f, 26.23f, 101.12f, 27.25f, 102.05f, 28.22f, 103.05f, 29.3f, 103.92f, 30.35f, 104.82f, 31.43f, 105.68f, 32.5f, 106.57f, 33.62f, 107.38f, 34.8f, 108.11f, 35.93f, 108.91f, 37.12f, 109.63f, 38.32f, 110.32f, 39.57f, 110.92f, 40.78f, 111.6f, 42.04f, 112.19f, 43.33f, 112.69f, 44.57f, 113.33f, 45.84f, 113.88f, 47.16f, 114.34f, 48.48f, 114.77f, 49.81f, 115.16f, 51.13f, 115.63f, 51.56f, 115.8f, 51.8f, 114.81f, 51.37f, 114.64f, 50.09f, 114.17f, 48.78f, 113.79f, 47.48f, 113.37f, 46.19f, 112.92f, 44.94f, 112.38f, 43.73f, 111.75f, 42.46f, 111.26f, 41.23f, 110.68f, 40.05f, 110.01f, 38.82f, 109.43f, 37.64f, 108.75f, 36.48f, 108.05f, 35.37f, 107.26f, 34.21f, 106.54f, 33.11f, 105.75f, 32.06f, 104.88f, 31f, 104.03f, 29.97f, 103.15f, 28.91f, 102.29f, 27.96f, 101.32f, 26.96f, 100.4f, 26.06f, 99.38f, 25.1f, 98.41f, 24.21f, 97.38f, 23.35f, 96.33f, 22.52f, 95.26f, 21.72f, 94.16f, 20.99f, 93.01f, 20.2f, 91.91f, 19.43f, 90.78f, 18.74f, 89.61f, 18.09f, 88.41f, 17.46f, 87.2f, 16.87f, 85.98f, 16.2f, 84.78f, 15.73f, 83.5f, 15.18f, 82.25f, 14.71f, 80.97f, 14.23f, 79.69f, 13.83f, 78.38f, 13.35f, 77.1f, 12.97f, 75.78f},
			{75.96f, 115.79f, 77.29f, 115.4f, 78.63f, 115.03f, 79.94f, 114.57f, 81.26f, 114.14f, 82.55f, 113.61f, 83.84f, 113.11f, 85.07f, 112.45f, 86.36f, 111.94f, 87.6f, 111.34f, 88.83f, 110.71f, 90.02f, 109.99f, 91.21f, 109.29f, 92.36f, 108.51f, 93.51f, 107.75f, 94.65f, 106.96f, 95.76f, 106.15f, 96.89f, 105.35f, 97.92f, 104.43f, 98.97f, 103.53f, 99.95f, 102.55f, 100.99f, 101.64f, 101.92f, 100.62f, 102.91f, 99.65f, 103.78f, 98.58f, 104.67f, 97.53f, 105.59f, 96.49f, 106.42f, 95.39f, 107.23f, 94.27f, 108.01f, 93.13f, 108.75f, 91.97f, 109.53f, 90.82f, 110.16f, 89.59f, 110.81f, 88.37f, 111.6f, 87.22f, 112.14f, 85.94f, 112.69f, 84.67f, 113.22f, 83.39f, 113.77f, 82.11f, 114.22f, 80.8f, 114.77f, 79.52f, 115.16f, 78.19f, 115.51f, 76.84f, 115.79f, 75.96f, 114.79f, 75.73f, 114.52f, 76.6f, 114.17f, 77.91f, 113.79f, 79.22f, 113.25f, 80.48f, 112.81f, 81.76f, 112.27f, 83.01f, 111.75f, 84.27f, 111.2f, 85.51f, 110.68f, 86.77f, 109.9f, 87.9f, 109.26f, 89.09f, 108.64f, 90.3f, 107.89f, 91.42f, 107.15f, 92.56f, 106.39f, 93.68f, 105.6f, 94.78f, 104.78f, 95.86f, 103.88f, 96.88f, 103.01f, 97.91f, 102.15f, 98.96f, 101.18f, 99.91f, 100.27f, 100.91f, 99.25f, 101.8f, 98.29f, 102.76f, 97.26f, 103.64f, 96.25f, 104.55f, 95.14f, 105.33f, 94.05f, 106.13f, 92.94f, 106.9f, 91.81f, 107.65f, 90.69f, 108.41f, 89.51f, 109.1f, 88.35f, 109.8f, 87.15f, 110.42f, 85.92f, 111.01f, 84.66f, 111.52f, 83.46f, 112.16f, 82.19f, 112.65f, 80.93f, 113.17f, 79.64f, 113.59f, 78.35f, 114.05f, 77.04f, 114.4f, 75.73f, 114.79f},
	};
	private LogoMark() {
	}

	/** The logo's outline as polygons ({x0, y0, x1, y1, ...}) on a 128-unit square. */
	static float[][] shapes() {
		return SHAPES;
	}
	private static final java.util.Map<String, Logo3D> SPINNING = new java.util.HashMap<>();
	private static final long START = System.nanoTime();

	/**
	 * The logo as a turning 3D gold object in the square where {@link #draw} would put the flat one. {@code site} names the place
	 * it is drawn (each gets its own texture).
	 */
	public static void draw3d(GuiGraphics g, String site, float x, float y, float size, float alpha) {
		float grow = size * 1.17f;
		SPINNING.computeIfAbsent(site, Logo3D::new).draw(g, x - (grow - size) / 2, y - (grow - size) / 2, grow,
				(System.nanoTime() - START) / 1e9, alpha);
	}

	/**
	 * The flat white logo (the launcher's mark) in the square where {@link #draw3d} would put the turning one, so the two can
	 * be swapped without moving anything. {@code alpha} fades it.
	 */
	public static void drawFlat(GuiGraphics g, float x, float y, float size, float alpha) {
		if (alpha <= 0.01f) {
			return;
		}
		float grow = size * 1.17f;
		int a = Math.max(1, Math.min(255, Math.round(alpha * 255)));
		draw(g, x - (grow - size) / 2, y - (grow - size) / 2, grow, a << 24 | 0xFFFFFF);
	}

	public static float width(float size) {
		return size;
	}
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "textures/gui/logo.png");
	private static final int TEXTURE_SIZE = 192;
	/** The logo at 192, 96, 48 and 24 pixels: the smallest one at least as big as it is drawn is used, so it stays smooth. */
	private static final Identifier[] LEVELS = {TEXTURE,
			Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "textures/gui/logo_96.png"),
			Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "textures/gui/logo_48.png"),
			Identifier.fromNamespaceAndPath(FeintCore.MOD_ID, "textures/gui/logo_24.png")};
	private static final int[] LEVEL_SIZES = {192, 96, 48, 24};
	public static void draw(GuiGraphics g, float x, float y, float size, int argb) {
		Matrix3x2fStack pose = g.pose();
		// Whole screen pixels for position and size, so the logo is not resampled across pixel boundaries.
		float gui = (float) net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale();
		x = Math.round(x * gui) / gui;
		y = Math.round(y * gui) / gui;
		size = Math.max(1, Math.round(size * gui)) / gui;
		pose.pushMatrix();
		pose.translate(x, y);
		blit(g, 0, 0, size, size, tint(argb));
		pose.popMatrix();
	}
	public static void drawSpinning(GuiGraphics g, float x, float y, float size, int argb, double time) {
		double angle = time * 0.45;
		float cos = (float) Math.cos(angle);
		float sin = (float) Math.sin(angle);
		float face = Math.max(0.08f, Math.abs(cos));
		int alpha = (argb >>> 24) & 0xFF;
		if (alpha == 0) {
			alpha = 0xFF;
		}
		int side = Math.round(size);
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(x + size / 2, y + size / 2);
		pose.scale(face, 1);
		pose.translate(-size / 2, -size / 2);
		int layers = 10;
		float depth = size * 0.1f * Math.abs(sin) / Math.max(face, 0.08f);
		float direction = Math.signum(sin) * Math.signum(cos == 0 ? 1 : cos);
		for (int i = layers; i >= 1; i--) {
			float offset = depth * i / layers * -direction;
			float shade = 0.20f + 0.55f * (1 - (float) i / layers);
			pose.pushMatrix();
			pose.translate(offset, 0);
			blit(g, 0, 0, side, side, alpha << 24 | shade(shade));
			pose.popMatrix();
		}
		blit(g, 0, 0, side, side, alpha << 24 | 0xFFFFFF);
		pose.popMatrix();

		float gleam = Math.max(0, cos) * Math.abs(sin);
		if (gleam > 0.05f) {
			float band = Math.max(1, size * face * 0.18f);
			float gx = x + size / 2 + size * face * 0.45f * sin - band / 2;
			g.fill(Math.round(gx), Math.round(y + size / 6), Math.round(gx + band), Math.round(y + size - size / 6),
					Math.round(gleam * 38) << 24 | 0xFFFFFF);
		}
	}
	/** Draws the logo {@code size} units wide at (x, y), from the level that fits its size on screen. */
	private static void blit(GuiGraphics g, float x, float y, float w, float h, int tint) {
		int level = MipLevels.pick(LEVEL_SIZES, MipLevels.screenPixels(g, w));
		int tex = LEVEL_SIZES[level];
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		pose.scale(w / tex, h / tex);
		g.blit(RenderPipelines.GUI_TEXTURED, LEVELS[level], 0, 0, 0, 0, tex, tex, tex, tex, tex, tex, tint);
		pose.popMatrix();
	}

	private static int shade(float brightness) {
		int v = Math.max(0, Math.min(255, Math.round(brightness * 255)));
		return v << 16 | v << 8 | v;
	}
	public static void drawGeometry(GuiGraphics g, float x, float y, float size, int argb) {
		float scale = size / UNIT;
		for (float[] shape : SHAPES) {
			fillPolygon(g, shape, x, y, scale, argb);
		}
	}

	private static int tint(int argb) {
		int alpha = (argb >>> 24) & 0xFF;
		return (alpha == 0 ? 0xFF : alpha) << 24 | 0xFFFFFF;
	}

	private static void fillPolygon(GuiGraphics g, float[] poly, float ox, float oy, float scale, int argb) {
		int points = poly.length / 2;
		float minY = Float.MAX_VALUE;
		float maxY = -Float.MAX_VALUE;
		for (int i = 0; i < points; i++) {
			float py = oy + poly[i * 2 + 1] * scale;
			minY = Math.min(minY, py);
			maxY = Math.max(maxY, py);
		}
		int y0 = (int) Math.floor(minY);
		int y1 = (int) Math.ceil(maxY);
		float[] crossings = new float[points];
		for (int y = y0; y < y1; y++) {
			float sampleY = y + 0.5f;
			int found = 0;
			for (int i = 0; i < points; i++) {
				int j = (i + 1) % points;
				float ay = oy + poly[i * 2 + 1] * scale;
				float by = oy + poly[j * 2 + 1] * scale;
				if (ay == by || sampleY < Math.min(ay, by) || sampleY >= Math.max(ay, by)) {
					continue;
				}
				float ax = ox + poly[i * 2] * scale;
				float bx = ox + poly[j * 2] * scale;
				crossings[found++] = ax + (sampleY - ay) / (by - ay) * (bx - ax);
			}
			if (found < 2) {
				continue;
			}
			java.util.Arrays.sort(crossings, 0, found);
			for (int i = 0; i + 1 < found; i += 2) {
				int left = Math.round(crossings[i]);
				int right = Math.round(crossings[i + 1]);
				if (right > left) {
					g.fill(left, y, right, y + 1, argb);
				}
			}
		}
	}
}
