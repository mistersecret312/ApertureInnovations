package net.mistersecret312.aperture_innovations.utilities;

import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.mistersecret312.aperture_innovations.entities.CubeEntity;

/**
 * Copying an entity's speed through a floor portal doesn't launch it back up to the height it fell from. Vanilla
 * living entities lose 2% of their vertical speed to air drag every tick, so a floor-to-floor loop shrinks with every
 * pass, and even without drag the result depends on where in a tick the entity crossed the portal. Instead, work out
 * how high above the portal the entity's fall started and launch it back up to exactly that height.
 */
public class LaunchUtil
{
	private static final double LIVING_VERTICAL_DRAG = 0.98;
	private static final int MAX_TICKS = 1200;

	/**
	 * How an entity falls: each tick its downward step grows to {@code (step + fallGravity) * drag}, and on the way
	 * up its upward step shrinks to {@code (step - riseGravity) * drag}.
	 */
	private record Physics(double riseGravity, double fallGravity, double drag) {}

	/**
	 * The speed that launches {@code entity} up to the top of the fall it is in, or NaN if we don't know how it falls
	 * right now (flying, gliding, swimming, no gravity and so on).
	 *
	 * @param heightAbovePortal how far above the portal the entity's centre is at the start of the tick
	 * @param fallStep          how far the entity moves down in that tick
	 * @param firstStepFraction how much of the first tick after the portal the entity spends moving at the launch
	 *                          speed before gravity and drag kick in: all of it for players, whose client starts the
	 *                          tick at the exit, and the rest of the tick after the crossing for everything else
	 */
	public static double launchSpeed(Entity entity, double heightAbovePortal, double fallStep, double firstStepFraction)
	{
		Physics physics = physicsOf(entity);
		if (physics == null || fallStep <= 0)
			return Double.NaN;

		double fallen = distanceFallenAtStep(fallStep, physics);
		if (Double.isNaN(fallen))
			return Double.NaN;

		return launchSpeedForHeight(heightAbovePortal + fallen, physics, firstStepFraction);
	}

	/**
	 * The step a living entity takes next tick, given the step it just took while falling freely.
	 */
	public static double nextStep(Entity entity, double lastStep)
	{
		return (lastStep - entity.getGravity()) * LIVING_VERTICAL_DRAG;
	}

	private static Physics physicsOf(Entity entity)
	{
		if (entity.isNoGravity() || entity.isInLiquid())
			return null;

		// CubeEntity.tick adds gravity before moving and has no vertical drag
		if (entity instanceof CubeEntity)
			return new Physics(0.08, 0.08, 1.0);

		if (!(entity instanceof LivingEntity living))
			return null;
		if (living.isFallFlying() || living.hasEffect(MobEffects.LEVITATION))
			return null;
		if (living instanceof Player player && player.getAbilities().flying)
			return null;

		double gravity = living.getGravity();
		if (gravity <= 0)
			return null;
		double fallGravity = living.hasEffect(MobEffects.SLOW_FALLING) ? Math.min(gravity, 0.01) : gravity;
		return new Physics(gravity, fallGravity, LIVING_VERTICAL_DRAG);
	}

	/**
	 * How far an entity has fallen from rest by the tick in which it moves down by {@code step}.
	 * NaN if it never falls that fast.
	 */
	private static double distanceFallenAtStep(double step, Physics physics)
	{
		double fallen = 0;
		double current = 0;
		for (int tick = 0; tick < MAX_TICKS; tick++)
		{
			double next = (current + physics.fallGravity()) * physics.drag();
			if (next >= step)
				return fallen + current * (step - current) / (next - current);
			fallen += current;
			current = next;
		}
		return Double.NaN;
	}

	private static double peakHeight(double launchSpeed, Physics physics, double firstStepFraction)
	{
		double height = 0;
		double velocity = launchSpeed;
		for (int tick = 0; tick < MAX_TICKS && velocity > 0; tick++)
		{
			height += tick == 0 ? velocity * firstStepFraction : velocity;
			velocity = (velocity - physics.riseGravity()) * physics.drag();
		}
		return height;
	}

	private static double launchSpeedForHeight(double height, Physics physics, double firstStepFraction)
	{
		double low = 0;
		double high = Math.max(1, height);
		while (peakHeight(high, physics, firstStepFraction) < height)
			high *= 2;

		for (int i = 0; i < 50; i++)
		{
			double mid = (low + high) / 2;
			if (peakHeight(mid, physics, firstStepFraction) < height)
				low = mid;
			else high = mid;
		}
		return high;
	}
}
