package justfatlard.pinata.gametest;

import justfatlard.pandorical.gametest.CreativePlacing;
import justfatlard.pandorical.gametest.Smoke;
import justfatlard.pinata.Pinata;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Items;

/**
 * The pinata sits in Functional Blocks straight after the decorated pot, the other block that
 * breaks open and spills what it holds.
 */
public final class CreativeTabPlacing implements FabricClientGameTest {
	private static final String MOD_ID = "pinata";

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, MOD_ID, session -> CreativePlacing.check(session, MOD_ID)
			.after(CreativeModeTabs.FUNCTIONAL_BLOCKS, Items.DECORATED_POT, Pinata.PINATA_BLOCK_ITEM)
			.verify());
		System.out.println("[pinata test] PASSED CreativeTabPlacing");
	}
}
