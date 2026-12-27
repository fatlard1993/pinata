package justfatlard.pinata;

import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * When a pinata goes up, the children come.
 *
 * <p>A pinata alone is a block you hit. A pinata with every child in the village
 * stood around it is an occasion, and the difference is about twenty lines. It is
 * also the only thing in this suite where the village reacts to something the
 * player did purely because it is fun, which seems worth having.
 *
 * <p>The children, and the one who offered, who shows the way and stops a while. The other adults
 * have jobs, and a farmer abandoning a field to watch somebody hit a sheep-shaped box would read as
 * a bug rather than a party.
 *
 * <p>The walk is driven the way poopsmith drives its villagers: WALK_TARGET
 * written with an expiry, re-asserted on a tick, because villagers are
 * brain-driven and a schedule behaviour will otherwise talk them out of it.
 */
public final class PinataParty {
	private PinataParty() {}

	/** Far enough to pull in a whole village's worth of children. */
	private static final int GATHER_RADIUS = 32;

	/** Slow. They are going to a party, not fleeing one. */
	private static final float WALK_SPEED = 0.5F;
	private static final int CLOSE_ENOUGH = 3;
	/** Ahead of the children, and about as fast as somebody being shown the way walks. */
	private static final float LEAD_SPEED = 0.6F;
	/** How long the one who offered stays before going back to work. */
	private static final int HOST_STAYS = 2400;

	/** Re-asserted faster than it expires, so one missed tick does not end the party. */
	private static final int MEMORY_TTL_TICKS = 100;
	private static final int REASSERT_INTERVAL = 40;

	/**
	 * When the party is over.
	 *
	 * <p>Dusk falls around twelve thousand, and a child who leaves at dusk is a
	 * child walking home in the dark. Eleven thousand sends them off with enough
	 * daylight to get inside, which is what anybody sensible would do with other
	 * people's children.
	 *
	 * <p>Nothing has to be undone to end it. The walk target carries an expiry, so
	 * simply not re-asserting it hands them back to their own schedule within five
	 * seconds and they take themselves home.
	 */
	private static final long HOME_TIME = 11000L;

	/** A party takes this long to be worth starting: guests have to walk there first. */
	private static final long A_PARTY = 1500L;

	/** Whether a party begun now would have anybody at it. */
	public static boolean stillTime(Level world) {
		return world.getOverworldClockTime() % 24000L < HOME_TIME - A_PARTY;
	}

	/** How far from the villager it may hang. */
	private static final int SPOT_RADIUS = 8;

	/**
	 * Somewhere outside to hang it: clear ground with room to swing, that {@code guest} can walk to
	 * and back from. Null when there is none.
	 */
	public static BlockPos findPartySpot(ServerLevel world, BlockPos near, BlockPos guest) {
		List<BlockPos> spots = walkableFrom(world, near, guest).stream()
			.filter(spot -> !spot.closerThan(guest, 2) && hasRoomToSwing(world, spot))
			.toList();
		return spots.isEmpty() ? null : spots.get(world.getRandom().nextInt(spots.size()));
	}

	private static boolean hasRoomToSwing(ServerLevel world, BlockPos spot) {
		if (world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spot.getX(), spot.getZ()) > spot.getY()) return false;
		if (!world.getBlockState(spot).canBeReplaced()) return false;
		if (!world.getBlockState(spot.below()).isSolidRender()) return false;
		if (!world.getBlockState(spot.above()).isAir()) return false;
		return Direction.Plane.HORIZONTAL.stream().allMatch(side -> top(world, spot.relative(side)) <= STEP);
	}

	/** Every place within reach of {@code near} that joins to {@code guest} by steps of one block, up or down. */
	private static Set<BlockPos> walkableFrom(ServerLevel world, BlockPos near, BlockPos guest) {
		Set<BlockPos> seen = new LinkedHashSet<>();
		ArrayDeque<BlockPos> next = new ArrayDeque<>();
		for (BlockPos start : List.of(guest, guest.above(), guest.below())) {
			if (canStand(world, start)) {
				seen.add(start);
				next.add(start);
				break;
			}
		}

		while (!next.isEmpty()) {
			BlockPos from = next.remove();
			for (Direction side : Direction.Plane.HORIZONTAL) {
				for (int dy = -1; dy <= 1; dy++) {
					BlockPos to = from.relative(side).above(dy);
					if (Math.abs(to.getX() - near.getX()) > SPOT_RADIUS || Math.abs(to.getY() - near.getY()) > SPOT_RADIUS
						|| Math.abs(to.getZ() - near.getZ()) > SPOT_RADIUS) continue;
					if (seen.contains(to) || !canStand(world, to)) continue;
					// A step needs headroom over the lower of the two.
					if (dy != 0 && top(world, (dy > 0 ? from : to).above(2)) > 0) continue;
					seen.add(to);
					next.add(to);
				}
			}
		}
		return seen;
	}

	/** Low enough to walk onto without a jump: a carpet, a slab, a little snow. */
	private static final double STEP = 0.5;

	private static boolean canStand(ServerLevel world, BlockPos feet) {
		if (!world.getFluidState(feet).isEmpty() || top(world, feet) > STEP || top(world, feet.above()) > 0) return false;
		double floor = top(world, feet.below());
		return top(world, feet) > 0 || (floor > STEP && floor <= 1);
	}

	/** How high a block stands in the way, 0 for none. Doors and gates a hand can open are no obstacle. */
	private static double top(ServerLevel world, BlockPos pos) {
		BlockState state = world.getBlockState(pos);
		if (state.getBlock() instanceof FenceGateBlock || DoorBlock.isWoodenDoor(state)) return 0;
		VoxelShape shape = state.getCollisionShape(world, pos);
		return shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
	}

	/**
	 * Point every child in earshot at the pinata.
	 *
	 * <p>Called on a tick while the block is still standing, so the crowd
	 * reassembles if somebody wanders off and disperses on its own once the
	 * pinata is broken and nothing is re-asserting anything.
	 */
	public static void gather(ServerLevel world, BlockPos pinata) {
		AABB around = new AABB(pinata).inflate(GATHER_RADIUS);
		List<Villager> children = world.getEntities(
			EntityTypeTest.forClass(Villager.class), around, Villager::isBaby);

		for (Villager child : children) {
			comeTo(child, pinata, WALK_SPEED);
		}
	}

	public static boolean shouldGatherThisTick(long gameTime) {
		return gameTime % REASSERT_INTERVAL == 0;
	}

	/** Pinatas somebody bought a party for, and the crowd that owes them attendance. */
	private static final java.util.Map<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>,
		java.util.Map<Long, Host>> PARTIES = new java.util.concurrent.ConcurrentHashMap<>();

	/** Whoever offered the party, and when they go back to what they were doing. */
	private record Host(java.util.UUID villager, long until) {}

	/** Whether {@code host} can get there on foot: one shut in at a trading post cannot show anybody the way. */
	public static boolean canShowTheWay(Villager host, BlockPos pinata) {
		var path = host.getNavigation().createPath(pinata, CLOSE_ENOUGH);
		return path != null && path.canReach();
	}

	/** Hangs it at {@code pinata}, full, and has {@code host} walk there and the children come. */
	public static void beginParty(ServerLevel world, BlockPos pinata, Villager host) {
		world.setBlockAndUpdate(pinata, Pinata.PINATA_BLOCK.defaultBlockState());
		PARTIES.computeIfAbsent(world.dimension(), key -> new java.util.concurrent.ConcurrentHashMap<>())
			.put(pinata.asLong(), new Host(host.getUUID(), world.getGameTime() + HOST_STAYS));
		comeTo(host, pinata, LEAD_SPEED);
	}

	private static void comeTo(Villager guest, BlockPos pinata, float speed) {
		// Being frightened outranks being invited.
		if (guest.getBrain().isActive(Activity.PANIC)) return;
		guest.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, new WalkTarget(pinata, speed, CLOSE_ENOUGH), MEMORY_TTL_TICKS);
		guest.getBrain().setMemoryWithExpiry(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(pinata), MEMORY_TTL_TICKS);
	}

	public static void forgetAll() {
		PARTIES.clear();
	}

	/**
	 * Re-gather the children at every party still standing.
	 *
	 * <p>A party ends when its pinata does. Nothing announces that, so the block
	 * is checked rather than trusted: broken, exploded, or replaced by somebody
	 * building a house on it all end the same way.
	 */
	public static void tickParties(ServerLevel world) {
		java.util.Map<Long, Host> here = PARTIES.get(world.dimension());
		if (here == null || here.isEmpty()) return;

		// A party is an afternoon. It does not reconvene at dawn either: an
		// unbroken pinata pulling every child off their routine every morning
		// forever is a haunting, not a celebration.
		if (world.getOverworldClockTime() % 24000L >= HOME_TIME) {
			here.clear();
			return;
		}

		here.entrySet().removeIf(party -> {
			BlockPos pos = BlockPos.of(party.getKey());
			if (!world.isLoaded(pos)) return false;

			if (!world.getBlockState(pos).is(Pinata.PINATA_BLOCK)) return true;

			gather(world, pos);
			Host host = party.getValue();
			if (world.getGameTime() < host.until() && world.getEntity(host.villager()) instanceof Villager offered) comeTo(offered, pos, LEAD_SPEED);
			return false;
		});
	}
}
