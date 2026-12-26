package justfatlard.pinata.gametest;

import justfatlard.pandorical.gametest.Smoke;
import justfatlard.pinata.PinataParty;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * A party's pinata hangs where the one who asked can walk: never on a roof, never over a wall,
 * and nowhere at all when they are shut in under one.
 */
public final class PartyWithinReach implements FabricClientGameTest {
	private static final int TRIES = 200;

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, "pinata", session -> {
			session.onServer(server -> {
				ServerLevel world = server.overworld();
				BlockPos guest = session.player().blockPosition().atY(150);
				fill(world, guest.offset(-10, -1, -10), guest.offset(10, 8, 10), Blocks.AIR);
				fill(world, guest.offset(-10, -1, -10), guest.offset(10, -1, 10), Blocks.STONE);
				// A house over the guest, its doorway to the south, and a wall across the north.
				fill(world, guest.offset(-3, 0, -3), guest.offset(3, 3, 3), Blocks.STONE);
				fill(world, guest.offset(-2, 0, -2), guest.offset(2, 2, 2), Blocks.AIR);
				fill(world, guest.offset(0, 0, 3), guest.offset(0, 1, 3), Blocks.AIR);
				fill(world, guest.offset(-10, 0, -3), guest.offset(10, 3, -3), Blocks.STONE);

				for (int i = 0; i < TRIES; i++) {
					BlockPos spot = PinataParty.findPartySpot(world, guest, guest);
					if (spot == null) throw new AssertionError("no spot was found with open ground outside the door");
					if (spot.getY() != guest.getY()) throw new AssertionError("the pinata was hung off the ground, at " + spot.subtract(guest));
					if (spot.getZ() < guest.getZ() - 3) throw new AssertionError("the pinata was hung over the wall, at " + spot.subtract(guest));
				}

				fill(world, guest.offset(0, 0, 3), guest.offset(0, 1, 3), Blocks.STONE);
				BlockPos shutIn = PinataParty.findPartySpot(world, guest, guest);
				if (shutIn != null) throw new AssertionError("a guest shut indoors was given a pinata outside, at " + shutIn.subtract(guest));
				fill(world, guest.offset(-10, -1, -10), guest.offset(10, 8, 10), Blocks.AIR);
			});
			System.out.println("[pinata test] PASSED PartyWithinReach");
		});
	}

	private static void fill(ServerLevel world, BlockPos from, BlockPos to, Block block) {
		BlockPos.betweenClosed(from, to).forEach(pos -> world.setBlockAndUpdate(pos, block.defaultBlockState()));
	}
}
