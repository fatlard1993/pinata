package justfatlard.pinata.gametest;

import java.util.concurrent.atomic.AtomicBoolean;
import justfatlard.pandorical.gametest.Smoke;
import justfatlard.pinata.Pinata;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;

/**
 * A /pinata spawn with a word it does not understand places nothing and says what the word was;
 * the same spawn written right places the pinata.
 */
public final class SpawnUnderstood implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, "pinata", session -> {
			java.util.concurrent.atomic.AtomicReference<BlockPos> standing = new java.util.concurrent.atomic.AtomicReference<>();
			session.onServer(server -> standing.set(session.player().blockPosition()));
			BlockPos at = standing.get().offset(3, 1, 0);
			String where = at.getX() + " " + at.getY() + " " + at.getZ();

			asConsole(session, "pinata spawn " + where + " hit=3 contents=minecraft:diamon 2");
			session.waitTicks(2);
			if (pinataAt(session, at)) throw new AssertionError("a spawn with a mistyped setting and item placed a pinata anyway");

			asConsole(session, "pinata spawn " + where + " hits=3 contents=minecraft:diamond 2");
			session.waitTicks(2);
			if (!pinataAt(session, at)) throw new AssertionError("a spawn written right placed no pinata");
			System.out.println("[pinata test] PASSED SpawnUnderstood");
		});
	}

	/** /pinata is an operator's, and the test's player is not one. */
	private static void asConsole(Smoke.Session session, String command) {
		session.onServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
	}

	private static boolean pinataAt(Smoke.Session session, BlockPos at) {
		AtomicBoolean found = new AtomicBoolean();
		session.onServer(server -> found.set(server.overworld().getBlockState(at).is(Pinata.PINATA_BLOCK)));
		return found.get();
	}
}
