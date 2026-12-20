package astryxion.chunkanimator.handler;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

/**
 * Holds context parameters required for animating chunks.
 *
 * @author Harley O'Connor
 */
public record AnimationContext(
		AnimationHandler.AnimationData animationData,
		BlockPos origin,
		long timeDif,
		LevelContext levelContext
) {

	public record LevelContext(
			double horizonHeight,
			int minY,
			int maxY
	) {

		public static LevelContext from(ClientLevel level) {
			// 26.4 removed ClientLevelData.getHorizonHeight; flat worlds used minY, others used 63.
			final double horizonHeight = level.getLevelData().voidDarknessOnsetRange() <= 1.0F
					? level.getMinY()
					: 63.0D;
			return new LevelContext(horizonHeight, level.dimensionType().minY(),
					level.dimensionType().minY() + level.dimensionType().height());
		}
	}
}
